from compare_match import match_products, names_match, normalize_name


def test_normalize_name():
    assert normalize_name(" 无线蓝牙耳机 ") == "无线蓝牙耳机"
    assert normalize_name("Yoga-Mat") == "yogamat"


def test_names_match_exact():
    assert names_match("运动水杯", "运动水杯")


def test_names_match_contains():
    assert names_match("运动水杯", "运动水杯500ml加厚")


def test_names_match_no_false_positive():
    assert not names_match("瑜伽垫", "智能手环")


def test_match_products_pairs():
    own = [{"productName": "运动水杯", "gmv7d": 1000, "sales7d": 50}]
    comp = [{"productName": "运动水杯500ml", "price": 39.9}]
    pairs = match_products(own, comp)
    assert len(pairs) == 1
    assert pairs[0]["matchId"] == "M1"
    assert pairs[0]["ownProductName"] == "运动水杯"
