from pathlib import Path
from datetime import datetime, timezone
from fastapi import APIRouter, Depends, HTTPException
from sqlalchemy.ext.asyncio import AsyncSession
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
import uuid

from ..database import get_db
from ..models import Product
from ..schemas import ProductCreate, ProductBulkCreate, ProductResponse, ProductSetIcon, ProductSetUnits
from ..auth import get_current_user
from ..services.inventory import next_inventory_number
from ..services.print_client import send_to_printer
from ..config import settings

router = APIRouter(prefix="/products", tags=["products"])

ICONS_DIR = Path(__file__).parent.parent.parent / "assets" / "icons"


async def _product_response(product: Product, print_labels: bool = True) -> ProductResponse:
    resp = ProductResponse.model_validate(product)
    if print_labels and settings.print_enabled:
        icon_bytes = None
        if product.icon_filename:
            icon_path = (ICONS_DIR / product.icon_filename).resolve()
            if icon_path.is_relative_to(ICONS_DIR.resolve()) and icon_path.exists():
                icon_bytes = icon_path.read_bytes()
        resp.print_warning = not await send_to_printer(
            inventory_number=product.inventory_number,
            name=product.name,
            created_at=product.created_at.strftime("%Y-%m-%d"),
            icon_filename=product.icon_filename,
            icon_bytes=icon_bytes,
            calories=product.calories,
            protein=product.protein,
        )
    return resp


@router.post("", response_model=ProductResponse)
async def create_product(
    body: ProductCreate,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    for attempt in range(2):
        try:
            async with db.begin():
                inv = await next_inventory_number(db)
                product = Product(**body.model_dump(), inventory_number=inv)
                db.add(product)
            await db.refresh(product)
            break
        except IntegrityError:
            if attempt == 1:
                raise
            await db.rollback()

    return await _product_response(product)


@router.post("/bulk", response_model=list[ProductResponse])
async def create_products_bulk(
    body: ProductBulkCreate,
    print_labels: bool = False,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    for attempt in range(2):
        created = []
        try:
            async with db.begin():
                for item in body.items:
                    inv = await next_inventory_number(db)
                    product = Product(**item.model_dump(), inventory_number=inv)
                    db.add(product)
                    created.append(product)
            break
        except IntegrityError:
            if attempt == 1:
                raise
            await db.rollback()
    return [await _product_response(product, print_labels) for product in created]


@router.get("/names")
async def product_names(
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    stmt = select(Product.name).where(Product.is_deleted == False).distinct().order_by(Product.name)  # noqa: E712
    result = await db.execute(stmt)
    return result.scalars().all()


@router.get("", response_model=list[ProductResponse])
async def list_products(
    q: str | None = None,
    include_deleted: bool = False,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    stmt = select(Product)
    if not include_deleted:
        stmt = stmt.where(Product.is_deleted == False)  # noqa: E712
    if q:
        stmt = stmt.where(Product.name.ilike(f"%{q}%"))
    stmt = stmt.order_by(Product.created_at.desc())
    result = await db.execute(stmt)
    return result.scalars().all()


@router.post("/{product_id}/reprint", response_model=ProductResponse)
async def reprint_product(
    product_id: uuid.UUID,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    product = await db.get(Product, product_id)
    if not product or product.is_deleted:
        raise HTTPException(status_code=404, detail="Product not found")

    return await _product_response(product)


@router.post("/{product_id}/icon", response_model=ProductResponse)
async def set_product_icon(
    product_id: uuid.UUID,
    body: ProductSetIcon,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    async with db.begin():
        product = await db.get(Product, product_id)
        if not product or product.is_deleted:
            raise HTTPException(status_code=404, detail="Product not found")
        product.icon_filename = body.icon_filename
    await db.refresh(product)
    return ProductResponse.model_validate(product)


@router.post("/{product_id}/units", response_model=ProductResponse)
async def set_product_units(
    product_id: uuid.UUID,
    body: ProductSetUnits,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    async with db.begin():
        product = await db.get(Product, product_id)
        if not product or product.is_deleted:
            raise HTTPException(status_code=404, detail="Product not found")
        product.units = body.units
    await db.refresh(product)
    return ProductResponse.model_validate(product)


@router.post("/{product_id}/delete", response_model=ProductResponse)
async def delete_product(
    product_id: uuid.UUID,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    async with db.begin():
        product = await db.get(Product, product_id)
        if not product or product.is_deleted:
            raise HTTPException(status_code=404, detail="Product not found")
        product.is_deleted = True
        product.deleted_at = datetime.now(timezone.utc)
        product.deleted_by = current_user

    await db.refresh(product)
    return ProductResponse.model_validate(product)


@router.post("/{product_id}/restore", response_model=ProductResponse)
async def restore_product(
    product_id: uuid.UUID,
    db: AsyncSession = Depends(get_db),
    current_user: str = Depends(get_current_user),
):
    async with db.begin():
        product = await db.get(Product, product_id)
        if not product or not product.is_deleted:
            raise HTTPException(status_code=404, detail="Product not found or not deleted")
        product.is_deleted = False
        product.deleted_at = None
        product.deleted_by = None
    await db.refresh(product)
    return ProductResponse.model_validate(product)
