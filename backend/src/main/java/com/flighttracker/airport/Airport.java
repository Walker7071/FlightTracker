package com.flighttracker.airport;

public record Airport(String iata, String name, String city, String country, double lat, double lon) {

    /** Great-circle distance to another airport in kilometres (haversine formula). */
    public double distanceKm(Airport other) {
        double r = 6371.0;
        double dLat = Math.toRadians(other.lat - lat);
        double dLon = Math.toRadians(other.lon - lon);
        double a = Math.pow(Math.sin(dLat / 2), 2)
                + Math.cos(Math.toRadians(lat)) * Math.cos(Math.toRadians(other.lat)) * Math.pow(Math.sin(dLon / 2), 2);
        return 2 * r * Math.asin(Math.sqrt(a));
    }
}
