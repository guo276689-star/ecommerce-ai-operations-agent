"""商品名匹配（与 backend CompareMatchUtil 规则一致）。"""

import re
import unicodedata


def normalize_name(name: str) -> str:
    if not name:
        return ""
    s = unicodedata.normalize("NFKC", str(name)).lower().strip()
    s = re.sub(r"[\s\-_/·•.,，。、'\"()（）\[\]【】]+", "", s)
    return s


def names_match(own_name: str, competitor_name: str) -> bool:
    a = normalize_name(own_name)
    b = normalize_name(competitor_name)
    if not a or not b:
        return False
    if a == b:
        return True
    short, long = (a, b) if len(a) <= len(b) else (b, a)
    if len(short) < 2:
        return False
    if short in long and len(short) / max(len(long), 1) >= 0.35:
        return True
    if long in short and len(long) / max(len(short), 1) >= 0.35:
        return True
    return False


def match_products(own_products: list[dict], competitor_products: list[dict]) -> list[dict]:
    """返回 matchedPairs: [{ matchId, ownProductName, competitorProductName, ... }]"""
    pairs: list[dict] = []
    used_comp: set[int] = set()
    match_id = 1
    for own in own_products:
        oname = own.get("productName") or own.get("product_name") or ""
        best_j = -1
        for j, comp in enumerate(competitor_products):
            if j in used_comp:
                continue
            cname = comp.get("productName") or comp.get("product_name") or ""
            if names_match(oname, cname):
                best_j = j
                break
        if best_j >= 0:
            used_comp.add(best_j)
            comp = competitor_products[best_j]
            pairs.append(
                {
                    "matchId": f"M{match_id}",
                    "ownProductName": oname,
                    "competitorProductName": comp.get("productName") or comp.get("product_name"),
                    "ownGmv7d": own.get("gmv7d"),
                    "ownSales7d": own.get("sales7d"),
                    "competitorPrice": comp.get("price"),
                    "competitorSalesEst": comp.get("salesEst"),
                }
            )
            match_id += 1
    return pairs
