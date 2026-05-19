from compare_insight import collect_allowed_names, filter_insights


def test_filter_insights_drops_hallucination():
    retrieval = {
        "matchedPairs": [
            {"matchId": "M1", "ownProductName": "运动水杯", "competitorProductName": "运动水杯Pro"}
        ],
        "allowedProductNames": ["运动水杯", "运动水杯Pro"],
    }
    allowed = collect_allowed_names(retrieval)
    parsed = {
        "insights": [
            {
                "productName": "运动水杯",
                "type": "price_risk",
                "summary": "竞品价更低",
                "evidenceIds": ["M1"],
            },
            {
                "productName": "不存在的虚构商品",
                "type": "neutral",
                "summary": "幻觉",
                "evidenceIds": [],
            },
        ],
        "disclaimer": "test",
    }
    out = filter_insights(parsed, allowed)
    assert len(out["insights"]) == 1
    assert out["insights"][0]["productName"] == "运动水杯"
