package com.gaadichahiye.app.data

data class IndianHub(
    val name: String,
    val city: String,
    val state: String,
    val lat: Double,
    val lng: Double
) {
    fun toGeoPoint(): GeoPoint = GeoPoint(
        lat = lat,
        lng = lng,
        label = "$name, $state",
        city = city,
        area = if (name != city) name else ""
    )

    fun toDestinationPoint(): DestinationPoint = DestinationPoint(
        label = name,
        city = city,
        lat = lat,
        lng = lng
    )
}

object IndianHubs {
    val ALL: List<IndianHub> = listOf(
        // West
        IndianHub("Mumbai", "Mumbai", "Maharashtra", 19.0760, 72.8777),
        IndianHub("Andheri East MIDC", "Mumbai", "Maharashtra", 19.1136, 72.8697),
        IndianHub("Navi Mumbai Vashi APMC", "Navi Mumbai", "Maharashtra", 19.0745, 73.0110),
        IndianHub("Bhiwandi Logistics Hub", "Thane", "Maharashtra", 19.2968, 73.0631),
        IndianHub("Thane", "Thane", "Maharashtra", 19.2183, 72.9781),
        IndianHub("Pune", "Pune", "Maharashtra", 18.5204, 73.8567),
        IndianHub("Chakan Industrial Phase II", "Pune", "Maharashtra", 18.7606, 73.8636),
        IndianHub("Pimpri-Chinchwad MIDC", "Pune", "Maharashtra", 18.6298, 73.7997),
        IndianHub("Nashik", "Nashik", "Maharashtra", 19.9975, 73.7898),
        IndianHub("Nagpur", "Nagpur", "Maharashtra", 21.1458, 79.0882),
        IndianHub("Aurangabad", "Aurangabad", "Maharashtra", 19.8762, 75.3433),
        IndianHub("Kolhapur", "Kolhapur", "Maharashtra", 16.7050, 74.2433),
        IndianHub("Ahmedabad", "Ahmedabad", "Gujarat", 23.0225, 72.5714),
        IndianHub("Sanand Auto Hub", "Ahmedabad", "Gujarat", 22.9901, 72.3818),
        IndianHub("Surat", "Surat", "Gujarat", 21.1702, 72.8311),
        IndianHub("Vadodara", "Vadodara", "Gujarat", 22.3072, 73.1812),
        IndianHub("Rajkot", "Rajkot", "Gujarat", 22.3039, 70.8022),
        IndianHub("Vapi GIDC", "Vapi", "Gujarat", 20.3717, 72.9046),
        IndianHub("Mundra Port", "Mundra", "Gujarat", 22.8394, 69.7219),
        // North
        IndianHub("Delhi", "Delhi", "Delhi", 28.6139, 77.2090),
        IndianHub("Okhla Industrial Estate", "Delhi", "Delhi", 28.5355, 77.2710),
        IndianHub("Sanjay Gandhi Transport Nagar", "Delhi", "Delhi", 28.7469, 77.1520),
        IndianHub("Gurugram", "Gurugram", "Haryana", 28.4595, 77.0266),
        IndianHub("Udyog Vihar Phase IV", "Gurugram", "Haryana", 28.5015, 77.0818),
        IndianHub("Manesar IMT", "Gurugram", "Haryana", 28.3547, 76.9378),
        IndianHub("Faridabad", "Faridabad", "Haryana", 28.4089, 77.3178),
        IndianHub("Noida", "Noida", "Uttar Pradesh", 28.5355, 77.3910),
        IndianHub("Noida Sector 63 Freight Park", "Noida", "Uttar Pradesh", 28.6279, 77.3812),
        IndianHub("Ghaziabad", "Ghaziabad", "Uttar Pradesh", 28.6692, 77.4538),
        IndianHub("Jaipur", "Jaipur", "Rajasthan", 26.9124, 75.7873),
        IndianHub("Vishwakarma Industrial Area", "Jaipur", "Rajasthan", 26.9855, 75.7764),
        IndianHub("Chandigarh", "Chandigarh", "Chandigarh", 30.7333, 76.7794),
        IndianHub("Ludhiana", "Ludhiana", "Punjab", 30.9010, 75.8573),
        IndianHub("Agra", "Agra", "Uttar Pradesh", 27.1767, 78.0081),
        IndianHub("Lucknow", "Lucknow", "Uttar Pradesh", 26.8467, 80.9462),
        IndianHub("Kanpur", "Kanpur", "Uttar Pradesh", 26.4499, 80.3319),
        IndianHub("Indore", "Indore", "Madhya Pradesh", 22.7196, 75.8577),
        IndianHub("Bhopal", "Bhopal", "Madhya Pradesh", 23.2599, 77.4126),
        // South
        IndianHub("Bengaluru", "Bengaluru", "Karnataka", 12.9716, 77.5946),
        IndianHub("Peenya Industrial Area", "Bengaluru", "Karnataka", 13.0285, 77.5197),
        IndianHub("Hosur", "Hosur", "Tamil Nadu", 12.7409, 77.8253),
        IndianHub("Hyderabad", "Hyderabad", "Telangana", 17.3850, 78.4867),
        IndianHub("LB Nagar Transport Yard", "Hyderabad", "Telangana", 17.3457, 78.5522),
        IndianHub("Chennai", "Chennai", "Tamil Nadu", 13.0827, 80.2707),
        IndianHub("Sriperumbudur", "Chennai", "Tamil Nadu", 12.9675, 79.9419),
        IndianHub("Coimbatore", "Coimbatore", "Tamil Nadu", 11.0168, 76.9558),
        IndianHub("Kochi", "Kochi", "Kerala", 9.9312, 76.2673),
        IndianHub("Vijayawada", "Vijayawada", "Andhra Pradesh", 16.5062, 80.6480),
        IndianHub("Visakhapatnam", "Visakhapatnam", "Andhra Pradesh", 17.6868, 83.2185),
        // East
        IndianHub("Kolkata", "Kolkata", "West Bengal", 22.5726, 88.3639),
        IndianHub("Bhubaneswar", "Bhubaneswar", "Odisha", 20.2961, 85.8245),
        IndianHub("Patna", "Patna", "Bihar", 25.5941, 85.1376),
        IndianHub("Guwahati", "Guwahati", "Assam", 26.1445, 91.7362)
    )

    val MAJOR_CITIES: List<IndianHub> = ALL.filter { it.name == it.city }

    fun search(query: String, limit: Int = 8): List<IndianHub> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return MAJOR_CITIES.take(limit)
        val prefixMatches = ALL.filter {
            it.name.lowercase().startsWith(q) || it.city.lowercase().startsWith(q)
        }
        val containsMatches = ALL.filter { hub ->
            hub !in prefixMatches && (
                hub.name.lowercase().contains(q) ||
                    hub.city.lowercase().contains(q) ||
                    hub.state.lowercase().contains(q)
                )
        }
        return (prefixMatches + containsMatches).take(limit)
    }

    fun findByName(raw: String): IndianHub? {
        val q = raw.trim().lowercase()
        if (q.isEmpty()) return null
        return ALL.firstOrNull { it.name.lowercase() == q }
            ?: ALL.firstOrNull { it.city.lowercase() == q }
            ?: ALL.firstOrNull { q.contains(it.city.lowercase()) }
    }

    fun nearestCity(lat: Double, lng: Double): IndianHub {
        return ALL.minBy { GeoMatcher.haversineKm(lat, lng, it.lat, it.lng) }
    }
}
