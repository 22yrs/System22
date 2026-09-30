package com.system22.gui.ui;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.system22.util.Http;
import com.system22.util.Warn;
import net.minecraft.client.Minecraft;

import java.net.URI;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.ZoneId;

public final class SunTimes {

    private static final String GEO_URL = "https://system22-auth.22yrs.workers.dev/geo";

    private static volatile double[] geo;
    private static volatile boolean asking;
    private static LocalDate day;
    private static int[] cached;

    private SunTimes() {}

    public static boolean located() { return geo != null; }

    static void ensure() {
        if (geo != null || asking) return;
        asking = true;
        HttpRequest req = HttpRequest.newBuilder(URI.create(GEO_URL))
                .timeout(Duration.ofSeconds(8))
                .header("User-Agent", Http.USER_AGENT)
                .GET()
                .build();
        Http.CLIENT.sendAsync(req, HttpResponse.BodyHandlers.ofString())
            .thenAccept(resp -> {
                if (resp.statusCode() != 200) return;
                JsonObject o = JsonParser.parseString(resp.body()).getAsJsonObject();
                geo = new double[]{o.get("lat").getAsDouble(), o.get("lon").getAsDouble()};
                Minecraft.getInstance().execute(Theme::refreshAuto);
            })
            .exceptionally(e -> {
                Warn.once("SunTimes.geo", e);
                return null;
            })
            .whenComplete((v, e) -> asking = false);
    }

    static int[] today() {
        double[] g = geo;
        if (g == null) return null;
        LocalDate d = LocalDate.now();
        if (!d.equals(day)) {
            cached = compute(g[0], g[1], d, ZoneId.systemDefault());
            day = d;
        }
        return cached;
    }

    static int[] compute(double lat, double lon, LocalDate d, ZoneId zone) {
        double y = 2 * Math.PI / 365 * (d.getDayOfYear() - 1);
        double eq = 229.18 * (0.000075 + 0.001868 * Math.cos(y) - 0.032077 * Math.sin(y)
                - 0.014615 * Math.cos(2 * y) - 0.040849 * Math.sin(2 * y));
        double decl = 0.006918 - 0.399912 * Math.cos(y) + 0.070257 * Math.sin(y) - 0.006758 * Math.cos(2 * y)
                + 0.000907 * Math.sin(2 * y) - 0.002697 * Math.cos(3 * y) + 0.00148 * Math.sin(3 * y);
        double la = Math.toRadians(lat);
        double cosH = Math.cos(Math.toRadians(90.833)) / (Math.cos(la) * Math.cos(decl)) - Math.tan(la) * Math.tan(decl);
        if (cosH >= 1) return new int[]{0, 0};
        if (cosH <= -1) return new int[]{0, 1440};
        double h = Math.toDegrees(Math.acos(cosH));
        int off = zone.getRules().getOffset(d.atTime(12, 0)).getTotalSeconds() / 60;
        int rise = (int) Math.round(720 - 4 * (lon + h) - eq) + off;
        int set = (int) Math.round(720 - 4 * (lon - h) - eq) + off;
        return new int[]{Math.floorMod(rise, 1440), Math.floorMod(set, 1440)};
    }
}
