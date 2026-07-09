package com.riskcontrol.ruleengine.function;

import com.googlecode.aviator.runtime.function.AbstractFunction;
import com.googlecode.aviator.runtime.type.AviatorObject;
import com.googlecode.aviator.runtime.type.AviatorRuntimeJavaType;

import java.util.Map;

public class GeoDistanceFunction extends AbstractFunction {

    private static final double EARTH_RADIUS_KM = 6371.0;

    @Override
    public AviatorObject call(Map<String, Object> env, AviatorObject arg1, AviatorObject arg2,
                              AviatorObject arg3, AviatorObject arg4) {
        double lat1 = ((Number) arg1.getValue(env)).doubleValue();
        double lng1 = ((Number) arg2.getValue(env)).doubleValue();
        double lat2 = ((Number) arg3.getValue(env)).doubleValue();
        double lng2 = ((Number) arg4.getValue(env)).doubleValue();

        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);

        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2) * Math.sin(dLng / 2);

        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return AviatorRuntimeJavaType.valueOf(EARTH_RADIUS_KM * c);
    }

    @Override
    public String getName() {
        return "geo_distance";
    }
}
