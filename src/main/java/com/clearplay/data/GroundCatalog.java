package com.clearplay.data;

import com.clearplay.model.Models.Ground;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Optional;

/**
 * Representative subset of grounds across India. Coordinates are approximate;
 * use the custom latitude/longitude fields for any other place.
 */
@Component
public class GroundCatalog {

    private final List<Ground> grounds = List.of(
            g("mum-wankhede", "Maharashtra", "Mumbai", "Wankhede Stadium", 18.9389, 72.8258),
            g("mum-oval", "Maharashtra", "Mumbai", "Oval Maidan", 18.9322, 72.8264),
            g("pune-mca", "Maharashtra", "Pune", "MCA International Stadium, Gahunje", 18.6677, 73.7066),
            g("ngp-vca", "Maharashtra", "Nagpur", "VCA Stadium, Jamtha", 21.0373, 79.0281),
            g("del-ajs", "Delhi", "New Delhi", "Arun Jaitley Stadium", 28.6379, 77.2432),
            g("lko-ekana", "Uttar Pradesh", "Lucknow", "BRSABV Ekana Stadium", 26.8112, 81.0206),
            g("knp-greenpark", "Uttar Pradesh", "Kanpur", "Green Park Stadium", 26.4830, 80.3500),
            g("kol-eden", "West Bengal", "Kolkata", "Eden Gardens", 22.5646, 88.3433),
            g("che-chepauk", "Tamil Nadu", "Chennai", "MA Chidambaram Stadium", 13.0627, 80.2792),
            g("blr-chinnaswamy", "Karnataka", "Bengaluru", "M. Chinnaswamy Stadium", 12.9788, 77.5996),
            g("hyd-uppal", "Telangana", "Hyderabad", "Rajiv Gandhi International Stadium", 17.4066, 78.5509),
            g("amd-nms", "Gujarat", "Ahmedabad", "Narendra Modi Stadium", 23.0919, 72.5975),
            g("rjt-nsk", "Gujarat", "Rajkot", "Niranjan Shah Stadium", 22.2927, 70.9996),
            g("jpr-sms", "Rajasthan", "Jaipur", "Sawai Mansingh Stadium", 26.8940, 75.8030),
            g("moh-bindra", "Punjab", "Mohali", "IS Bindra Stadium", 30.6910, 76.7370),
            g("ind-holkar", "Madhya Pradesh", "Indore", "Holkar Stadium", 22.7243, 75.8793),
            g("pat-moin", "Bihar", "Patna", "Moin-ul-Haq Stadium", 25.6104, 85.1431),
            g("rnc-jsca", "Jharkhand", "Ranchi", "JSCA International Stadium", 23.3075, 85.2775),
            g("cut-barabati", "Odisha", "Cuttack", "Barabati Stadium", 20.4812, 85.8638),
            g("gwh-barsapara", "Assam", "Guwahati", "Barsapara Cricket Stadium", 26.1384, 91.7750),
            g("vsk-aca", "Andhra Pradesh", "Visakhapatnam", "ACA-VDCA Cricket Stadium", 17.7994, 83.3500),
            g("tvm-greenfield", "Kerala", "Thiruvananthapuram", "Greenfield International Stadium", 8.5584, 76.8830)
    );

    private static Ground g(String id, String state, String district, String name, double lat, double lon) {
        return new Ground(id, state, district, name, lat, lon);
    }

    public List<Ground> all() {
        return grounds;
    }

    public Optional<Ground> find(String id) {
        if (id == null) {
            return Optional.empty();
        }
        return grounds.stream().filter(x -> x.id().equals(id)).findFirst();
    }

    public Ground defaultGround() {
        return grounds.get(0);
    }
}
