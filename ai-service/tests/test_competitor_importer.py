import pandas as pd
import pytest

from competitor_importer import normalize_competitor_dataframe, validate_competitor_file
import tempfile
from pathlib import Path


def test_normalize_messy_columns():
    df = pd.DataFrame(
        {
            "产品名称": ["运动水杯", "耳机"],
            "售价": [35.9, 129],
            "抓取日期": ["2026-05-18", "2026-05-17"],
        }
    )
    out, warnings = normalize_competitor_dataframe(df)
    assert list(out.columns) == ["商品名", "价格", "销量", "排名", "快照日期"]
    assert len(out) == 2
    assert out.iloc[0]["商品名"] == "运动水杯"


def test_normalize_missing_price_and_date():
    df = pd.DataFrame({"标题": ["A商品", "B商品"]})
    out, warnings = normalize_competitor_dataframe(df)
    assert len(out) == 2
    assert any("价格" in w for w in warnings)
    assert any("日期" in w for w in warnings)


def test_validate_accepts_after_normalize(tmp_path: Path):
    p = tmp_path / "c.csv"
    p.write_text("name,amount\n商品1,10\n", encoding="utf-8-sig")
    result = validate_competitor_file(str(p))
    assert result["valid"] is True
    assert result["validProductRows"] >= 1
