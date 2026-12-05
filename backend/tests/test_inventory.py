import pytest
from unittest.mock import AsyncMock, MagicMock
from app.services.inventory import next_inventory_number


# Python 3.13: AsyncMock child mocks are also AsyncMock, so we must pin
# execute.return_value to MagicMock explicitly; otherwise scalar_one() is async.


@pytest.mark.asyncio
async def test_increments_from_zero():
    counter = MagicMock(last_number=0)
    db = AsyncMock()
    db.execute.return_value = MagicMock()
    db.execute.return_value.scalar_one.return_value = counter
    result = await next_inventory_number(db)
    assert result == "0001"
    assert counter.last_number == 1


@pytest.mark.asyncio
async def test_increments_from_middle():
    counter = MagicMock(last_number=42)
    db = AsyncMock()
    db.execute.return_value = MagicMock()
    db.execute.return_value.scalar_one.return_value = counter
    result = await next_inventory_number(db)
    assert result == "0043"


@pytest.mark.asyncio
async def test_wraps_at_9999():
    counter = MagicMock(last_number=9999)
    db = AsyncMock()
    db.execute.return_value = MagicMock()
    db.execute.return_value.scalar_one.return_value = counter
    result = await next_inventory_number(db)
    assert result == "0001"
    assert counter.last_number == 1


@pytest.mark.asyncio
async def test_zero_pads_to_four_digits():
    counter = MagicMock(last_number=8)
    db = AsyncMock()
    db.execute.return_value = MagicMock()
    db.execute.return_value.scalar_one.return_value = counter
    result = await next_inventory_number(db)
    assert result == "0009"
def test_bulk_nutrition_round_trips_from_request_to_response():
    from datetime import datetime, timezone
    from uuid import uuid4
    from app.models import Product
    from app.schemas import ProductBulkCreate, ProductResponse

    request = ProductBulkCreate(items=[
        {"name": "Milk", "calories": 0, "protein": 12},
        {"name": "Tea"},
    ])
    responses = [
        ProductResponse.model_validate(Product(
            **item.model_dump(), id=uuid4(), inventory_number=f"{index:04}",
            created_at=datetime.now(timezone.utc), is_deleted=False,
        )).model_dump()
        for index, item in enumerate(request.items, start=1)
    ]
    assert [(row["calories"], row["protein"]) for row in responses] == [(0, 12), (None, None)]
