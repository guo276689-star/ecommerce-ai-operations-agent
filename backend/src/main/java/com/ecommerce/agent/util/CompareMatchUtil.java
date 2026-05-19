package com.ecommerce.agent.util;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

public final class CompareMatchUtil {

    private static final Pattern STRIP = Pattern.compile("[\\s\\-_/·•.,，。、'\"()（）\\[\\]【】]+");

    private CompareMatchUtil() {
    }

    public static String normalize(String name) {
        if (name == null || name.isBlank()) {
            return "";
        }
        String s = Normalizer.normalize(name.trim(), Normalizer.Form.NFKC).toLowerCase();
        return STRIP.matcher(s).replaceAll("");
    }

    public static boolean namesMatch(String ownName, String competitorName) {
        String a = normalize(ownName);
        String b = normalize(competitorName);
        if (a.isEmpty() || b.isEmpty()) {
            return false;
        }
        if (a.equals(b)) {
            return true;
        }
        String shortS = a.length() <= b.length() ? a : b;
        String longS = a.length() <= b.length() ? b : a;
        if (shortS.length() < 2) {
            return false;
        }
        if (longS.contains(shortS)) {
            return (double) shortS.length() / longS.length() >= 0.35;
        }
        if (shortS.contains(longS)) {
            return (double) longS.length() / shortS.length() >= 0.35;
        }
        return false;
    }

    public static List<Map<String, Object>> matchProducts(
            List<Map<String, Object>> ownProducts,
            List<Map<String, Object>> competitorProducts) {
        List<Map<String, Object>> pairs = new ArrayList<>();
        Set<Integer> usedComp = new HashSet<>();
        int matchId = 1;
        for (Map<String, Object> own : ownProducts) {
            String oname = stringVal(own.get("productName"));
            int bestJ = -1;
            for (int j = 0; j < competitorProducts.size(); j++) {
                if (usedComp.contains(j)) {
                    continue;
                }
                String cname = stringVal(competitorProducts.get(j).get("productName"));
                if (namesMatch(oname, cname)) {
                    bestJ = j;
                    break;
                }
            }
            if (bestJ >= 0) {
                usedComp.add(bestJ);
                Map<String, Object> comp = competitorProducts.get(bestJ);
                Map<String, Object> pair = new LinkedHashMap<>();
                pair.put("matchId", "M" + matchId);
                pair.put("ownProductName", oname);
                pair.put("competitorProductName", stringVal(comp.get("productName")));
                pair.put("ownGmv7d", own.get("gmv7d"));
                pair.put("ownSales7d", own.get("sales7d"));
                pair.put("competitorPrice", comp.get("price"));
                pair.put("competitorSalesEst", comp.get("salesEst"));
                pairs.add(pair);
                matchId++;
            }
        }
        return pairs;
    }

    private static String stringVal(Object o) {
        return o == null ? "" : String.valueOf(o);
    }
}
