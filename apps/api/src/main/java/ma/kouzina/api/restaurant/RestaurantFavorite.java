package ma.kouzina.api.restaurant;

import java.time.Instant;

import jakarta.persistence.*;
import ma.kouzina.api.user.User;

@Entity
@Table(name = "restaurant_favorites")
public class RestaurantFavorite {
    @Id @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @ManyToOne(fetch = FetchType.LAZY) @JoinColumn(name = "user_id", nullable = false)
    private User user;
    @Column(name = "external_id", nullable = false, length = 120)
    private String externalId;
    @Column(nullable = false, length = 40)
    private String source = "OSM";
    @Column(nullable = false)
    private String name;
    @Column(length = 120)
    private String cuisine;
    @Column(length = 500)
    private String address;
    private Double lat;
    private Double lon;
    @Column(length = 500)
    private String url;
    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    public Long getId() { return id; }
    public User getUser() { return user; }
    public void setUser(User user) { this.user = user; }
    public String getExternalId() { return externalId; }
    public void setExternalId(String externalId) { this.externalId = externalId; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getName() { return name; }
    public void setName(String name) { this.name = name; }
    public String getCuisine() { return cuisine; }
    public void setCuisine(String cuisine) { this.cuisine = cuisine; }
    public String getAddress() { return address; }
    public void setAddress(String address) { this.address = address; }
    public Double getLat() { return lat; }
    public void setLat(Double lat) { this.lat = lat; }
    public Double getLon() { return lon; }
    public void setLon(Double lon) { this.lon = lon; }
    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }
    public Instant getCreatedAt() { return createdAt; }
}

