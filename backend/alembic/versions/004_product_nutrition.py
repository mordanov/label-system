"""Add optional nutrition values to products.

Revision ID: 004
Revises: 003
"""
from alembic import op
import sqlalchemy as sa

revision = '004'
down_revision = '003'
branch_labels = None
depends_on = None


def upgrade() -> None:
    op.add_column('products', sa.Column('calories', sa.Integer(), nullable=True))
    op.add_column('products', sa.Column('protein', sa.Integer(), nullable=True))


def downgrade() -> None:
    op.drop_column('products', 'protein')
    op.drop_column('products', 'calories')
