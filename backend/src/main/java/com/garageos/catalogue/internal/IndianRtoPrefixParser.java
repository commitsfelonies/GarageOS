package com.garageos.catalogue.internal;

import com.garageos.catalogue.CatalogueReadApi.ParsedRtoPrefix;

import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure deterministic Indian Vehicle Registration Number (VRN) validator and local state/RTO prefix resolver.
 * Never performs external government or RTO portal lookups.
 */
final class IndianRtoPrefixParser {

    private static final Pattern STANDARD_INDIAN_VRN =
        Pattern.compile("^([A-Z]{2})([0-9]{1,2})([A-Z]{0,3})([0-9]{1,4})$");

    private static final Pattern BH_SERIES_VRN =
        Pattern.compile("^([0-9]{2})BH([0-9]{4})([A-Z]{1,2})$");

    private static final Map<String, String> STATE_NAMES = Map.ofEntries(
        Map.entry("AN", "Andaman & Nicobar Islands"),
        Map.entry("AP", "Andhra Pradesh"),
        Map.entry("AR", "Arunachal Pradesh"),
        Map.entry("AS", "Assam"),
        Map.entry("BR", "Bihar"),
        Map.entry("CG", "Chhattisgarh"),
        Map.entry("CH", "Chandigarh"),
        Map.entry("DD", "Dadra & Nagar Haveli and Daman & Diu"),
        Map.entry("DL", "Delhi"),
        Map.entry("GA", "Goa"),
        Map.entry("GJ", "Gujarat"),
        Map.entry("HP", "Himachal Pradesh"),
        Map.entry("HR", "Haryana"),
        Map.entry("JH", "Jharkhand"),
        Map.entry("JK", "Jammu & Kashmir"),
        Map.entry("KA", "Karnataka"),
        Map.entry("KL", "Kerala"),
        Map.entry("LA", "Ladakh"),
        Map.entry("LD", "Lakshadweep"),
        Map.entry("MH", "Maharashtra"),
        Map.entry("ML", "Meghalaya"),
        Map.entry("MN", "Manipur"),
        Map.entry("MP", "Madhya Pradesh"),
        Map.entry("MZ", "Mizoram"),
        Map.entry("NL", "Nagaland"),
        Map.entry("OD", "Odisha"),
        Map.entry("OR", "Odisha"),
        Map.entry("PB", "Punjab"),
        Map.entry("PY", "Puducherry"),
        Map.entry("RJ", "Rajasthan"),
        Map.entry("SK", "Sikkim"),
        Map.entry("TG", "Telangana"),
        Map.entry("TN", "Tamil Nadu"),
        Map.entry("TR", "Tripura"),
        Map.entry("TS", "Telangana"),
        Map.entry("UK", "Uttarakhand"),
        Map.entry("UP", "Uttar Pradesh"),
        Map.entry("WB", "West Bengal")
    );

    private static final Map<String, String> KNOWN_RTO_OFFICES = Map.ofEntries(
        Map.entry("MH01", "Mumbai South (Tardeo RTO)"),
        Map.entry("MH02", "Mumbai West (Andheri RTO)"),
        Map.entry("MH03", "Mumbai East (Wadala RTO)"),
        Map.entry("MH04", "Thane RTO"),
        Map.entry("MH12", "Pune RTO"),
        Map.entry("MH14", "Pimpri-Chinchwad RTO"),
        Map.entry("MH43", "Navi Mumbai (Vashi RTO)"),
        Map.entry("KA01", "Bengaluru Central (Koramangala RTO)"),
        Map.entry("KA02", "Bengaluru West (Rajajinagar RTO)"),
        Map.entry("KA03", "Bengaluru East (Indiranagar RTO)"),
        Map.entry("KA04", "Bengaluru North (Yeshwanthpur RTO)"),
        Map.entry("KA05", "Bengaluru South (Jayanagar RTO)"),
        Map.entry("KA51", "Bengaluru Electronics City RTO"),
        Map.entry("DL01", "Mall Road North Delhi RTO"),
        Map.entry("DL02", "Tilak Marg New Delhi RTO"),
        Map.entry("DL03", "Sheikh Sarai South Delhi RTO"),
        Map.entry("DL04", "Janakpuri West Delhi RTO"),
        Map.entry("DL08", "Wazirpur North-West Delhi RTO"),
        Map.entry("DL10", "Raja Garden West Delhi RTO"),
        Map.entry("TN01", "Chennai Central (Ayanavaram RTO)"),
        Map.entry("TN07", "Chennai South (Thiruvanmiyur RTO)"),
        Map.entry("TN09", "Chennai West (KK Nagar RTO)"),
        Map.entry("TN37", "Coimbatore South RTO"),
        Map.entry("GJ01", "Ahmedabad RTO"),
        Map.entry("GJ05", "Surat RTO"),
        Map.entry("GJ06", "Vadodara RTO"),
        Map.entry("HR26", "Gurugram RTO"),
        Map.entry("HR51", "Faridabad RTO"),
        Map.entry("UP14", "Ghaziabad RTO"),
        Map.entry("UP16", "Gautam Buddha Nagar (Noida RTO)"),
        Map.entry("UP32", "Lucknow RTO"),
        Map.entry("TS09", "Hyderabad Central (Khairatabad RTA)"),
        Map.entry("TG09", "Hyderabad Central (Khairatabad RTA)"),
        Map.entry("KL01", "Thiruvananthapuram RTO"),
        Map.entry("KL07", "Ernakulam (Kochi RTO)"),
        Map.entry("WB02", "Kolkata (Beltala PVD)"),
        Map.entry("RJ14", "Jaipur South RTO"),
        Map.entry("PB10", "Ludhiana RTO"),
        Map.entry("CH01", "Chandigarh RLA")
    );

    private IndianRtoPrefixParser() {
    }

    static ParsedRtoPrefix parse(String raw) {
        if (raw == null || raw.isBlank()) {
            return new ParsedRtoPrefix(false, "", false, null, null, null, null,
                "Enter a registration number such as MH12AB1234 or 24BH1234AA.");
        }
        String normalized = raw.replaceAll("[^A-Za-z0-9]", "").toUpperCase(Locale.ROOT);

        Matcher bhMatcher = BH_SERIES_VRN.matcher(normalized);
        if (bhMatcher.matches()) {
            return new ParsedRtoPrefix(
                true,
                normalized,
                true,
                "BH",
                "All-India Bharat Series (BH)",
                normalized.substring(0, 4),
                "MoRTH Bharat Series (" + bhMatcher.group(1) + " registration batch)",
                "Valid Bharat (BH) registration format. Confirm make/variant below."
            );
        }

        Matcher stdMatcher = STANDARD_INDIAN_VRN.matcher(normalized);
        if (stdMatcher.matches()) {
            String stateCode = stdMatcher.group(1);
            String districtDigits = stdMatcher.group(2).length() == 1 ? "0" + stdMatcher.group(2) : stdMatcher.group(2);
            String rtoPrefix = stateCode + districtDigits;
            String stateName = STATE_NAMES.get(stateCode);
            if (stateName == null) {
                return new ParsedRtoPrefix(
                    false,
                    normalized,
                    false,
                    stateCode,
                    null,
                    rtoPrefix,
                    null,
                    "State prefix '" + stateCode + "' is not a recognised Indian state/UT code; manual entry remains supported."
                );
            }
            String office = KNOWN_RTO_OFFICES.getOrDefault(
                rtoPrefix,
                stateName + " District RTO (" + rtoPrefix + ")"
            );
            return new ParsedRtoPrefix(
                true,
                normalized,
                false,
                stateCode,
                stateName,
                rtoPrefix,
                office,
                "Valid Indian registration format (" + stateName + " · " + office + ")."
            );
        }

        return new ParsedRtoPrefix(
            false,
            normalized,
            false,
            null,
            null,
            null,
            null,
            "Non-standard Indian registration format; you can still save and manage your vehicle manually."
        );
    }
}
