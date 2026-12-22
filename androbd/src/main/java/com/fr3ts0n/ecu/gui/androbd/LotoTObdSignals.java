package com.fr3ts0n.ecu.gui.androbd;

import com.fr3ts0n.ecu.EcuDataItem;
import com.fr3ts0n.ecu.EcuDataItems;
import com.fr3ts0n.ecu.EcuDataPv;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.ArrayList;
import java.util.Comparator;

/** Reads decoded measurements without depending on an activity or WebView. */
final class LotoTObdSignals
{
    static JSONArray collect(String source)
    {
        JSONArray signals = new JSONArray();
        try
        {
            ArrayList<EcuDataItem> updatedItems = new ArrayList<>();
            for (EcuDataItem item : EcuDataItems.byMnemonic.values())
            {
                if (item == null || item.pv == null || ("not_measured".equals(item.availability) && item.updatedAt <= 0L)) continue;
                updatedItems.add(item);
            }
            java.util.Collections.sort(updatedItems, (a, b) -> {
                int order = Integer.compare(a.pid, b.pid);
                if (order == 0) order = Integer.compare(a.ofs, b.ofs);
                if (order == 0) order = String.valueOf(a.pv.get(EcuDataPv.FID_MNEMONIC))
                        .compareTo(String.valueOf(b.pv.get(EcuDataPv.FID_MNEMONIC)));
                return order;
            });

            for (EcuDataItem item : updatedItems)
            {
                Object value = item.pv.get(EcuDataPv.FID_VALUE);
                boolean measured = "measured".equals(item.availability) && item.updatedAt > 0L;
                boolean stale = measured && System.currentTimeMillis() - item.updatedAt > 60_000L;
                if (!measured || stale) value = JSONObject.NULL;
                else if (value instanceof Number)
                {
                    double numeric = ((Number) value).doubleValue();
                    if (!Double.isFinite(numeric)) continue;
                    value = numeric;
                }
                else
                {
                    if (value == null) continue;
                    String stringValue = String.valueOf(value).trim();
                    if (stringValue.isEmpty()
                            || "n/a".equalsIgnoreCase(stringValue)
                            || "nan".equalsIgnoreCase(stringValue)) continue;
                    value = stringValue;
                }

                Object mnemonicObject = item.pv.get(EcuDataPv.FID_MNEMONIC);
                String mnemonic = mnemonicObject == null
                        ? String.format(java.util.Locale.ROOT, "PID_%02X_%d", item.pid, item.ofs)
                        : String.valueOf(mnemonicObject);
                Object descriptionObject = item.pv.get(EcuDataPv.FID_DESCRIPT);
                String description = descriptionObject == null
                        ? mnemonic : String.valueOf(descriptionObject);

                JSONObject signal = new JSONObject();
                signal.put("key", String.format(java.util.Locale.ROOT, "%02X.%d.%s", item.pid, item.ofs, mnemonic));
                signal.put("mnemonic", mnemonic);
                signal.put("label", description);
                signal.put("value", value);
                signal.put("availability", stale ? "stale" : item.availability);
                signal.put("unit", item.pv.getUnits());
                signal.put("pid", item.pid);
                signal.put("offset", item.ofs);
                signal.put("updated_at", item.updatedAt);
                signal.put("source", "obd");
                signal.put("simulated", "demo".equals(source));

                Object minObject = item.pv.get(EcuDataPv.FID_MIN);
                if (minObject instanceof Number)
                {
                    double min = ((Number) minObject).doubleValue();
                    if (Double.isFinite(min)) signal.put("min", min);
                }
                Object maxObject = item.pv.get(EcuDataPv.FID_MAX);
                if (maxObject instanceof Number)
                {
                    double max = ((Number) maxObject).doubleValue();
                    if (Double.isFinite(max)) signal.put("max", max);
                }
                signals.put(signal);
            }
        }
        catch (Exception ignored) { /* Registry may be rebuilding after a service change. */ }
        if ("obd".equals(source) && !com.fr3ts0n.ecu.prot.obd.ElmProt.runDemo) {
            try {
                for (com.fr3ts0n.ecu.prot.obd.Peugeot208Profile.Reading r : CommService.elm.peugeotProfile().readings(System.currentTimeMillis())) {
                    JSONObject item = new JSONObject();
                    String key = String.format(java.util.Locale.ROOT, "PSA_%02X_%s", r.lid, r.key);
                    item.put("key", key); item.put("mnemonic", key.toLowerCase(java.util.Locale.ROOT));
                    item.put("label", r.label); item.put("unit", r.unit); item.put("value", r.value);
                    item.put("updated_at", r.time); item.put("source", "obd"); item.put("availability", "measured");
                    item.put("profile", "EDC17C10_BR2_candidate"); item.put("validation", "response_valid_formula_unverified"); item.put("ecu_address","688"); item.put("lid", r.lid); item.put("pid", r.lid);
                    signals.put(item);
                }
            } catch (Exception ignored) {}
        }
        if ("obd".equals(source) && !com.fr3ts0n.ecu.prot.obd.ElmProt.runDemo && CommService.elm != null) {
            try {
                for (var r : CommService.elm.audiProfile().readings(System.currentTimeMillis())) {
                    var d=r.definition(); JSONObject item=new JSONObject();
                    String key=String.format(java.util.Locale.ROOT,"VAG_%03X_%04X",d.address(),d.did());
                    item.put("key",key);item.put("mnemonic","candidate_"+d.key());item.put("label",d.label());item.put("unit",d.unit());
                    item.put("value",r.value());item.put("updated_at",r.time());item.put("source","obd");item.put("availability","measured");
                    item.put("profile","EA288_CUWA_candidate");item.put("validation","response_valid_formula_unverified");
                    item.put("unit_status",com.fr3ts0n.ecu.prot.obd.AudiReviewPolicy.unitStatus(d));
                    item.put("pid",d.did());item.put("ecu_address",String.format(java.util.Locale.ROOT,"%03X",d.address()));
                    String equivalent=com.fr3ts0n.ecu.prot.obd.AudiDashboardEquivalent.evidence(d);
                    if(!equivalent.isEmpty())item.put("dashboard_evidence",equivalent);
                    signals.put(item);
                }
            }catch(Exception ignored){}
        }
        return signals;
    }
}
