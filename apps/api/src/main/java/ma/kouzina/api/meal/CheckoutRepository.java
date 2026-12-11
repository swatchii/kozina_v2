package ma.kouzina.api.meal;

import java.time.Instant;
import java.util.*;
import ma.kouzina.api.meal.MealModels.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import com.fasterxml.jackson.databind.ObjectMapper;

@Repository
public class CheckoutRepository {
    private final NamedParameterJdbcTemplate jdbc;
    private final ObjectMapper json;
    public CheckoutRepository(NamedParameterJdbcTemplate jdbc,ObjectMapper json) { this.jdbc=jdbc;this.json=json; }
    public void lockUser(long user) { jdbc.queryForObject("SELECT id FROM users WHERE id=:user FOR UPDATE",Map.of("user",user),Long.class); }
    public int activeQuotes(long user,Instant now) {
        return jdbc.queryForObject("SELECT count(*) FROM meal_quotes WHERE user_id=:user AND expires_at>:now",
                Map.of("user",user,"now",java.sql.Timestamp.from(now)),Integer.class);
    }
    public void saveQuote(long user,long recipeId,Quote q) {
        jdbc.update("INSERT INTO meal_quotes(id,user_id,recipe_id,expires_at,snapshot) VALUES (:id,:user,:recipe,:expiry,CAST(:snapshot AS jsonb))",
                Map.of("id",q.id(),"user",user,"recipe",recipeId,"expiry",java.sql.Timestamp.from(q.expiresAt()),"snapshot",write(q)));
    }
    public record StoredQuote(long recipeId,Instant expiresAt,Quote quote) { }
    public Optional<StoredQuote> quote(UUID id,long user) {
        return jdbc.query("SELECT recipe_id,expires_at,snapshot::text FROM meal_quotes WHERE id=:id AND user_id=:user FOR UPDATE",
                Map.of("id",id,"user",user),(rs,n)->new StoredQuote(rs.getLong(1),rs.getTimestamp(2).toInstant(),read(rs.getString(3),Quote.class))).stream().findFirst();
    }
    public record StoredOrder(Order order,String fingerprint) { }
    public Optional<StoredOrder> replay(long user,UUID key) {
        return jdbc.query("SELECT snapshot::text,fingerprint FROM meal_orders WHERE user_id=:user AND idempotency_key=:key",
                Map.of("user",user,"key",key),(rs,n)->new StoredOrder(read(rs.getString(1),Order.class),rs.getString(2))).stream().findFirst();
    }
    public boolean consumed(UUID quoteId) {
        return Boolean.TRUE.equals(jdbc.queryForObject("SELECT EXISTS(SELECT 1 FROM meal_orders WHERE quote_id=:id)",Map.of("id",quoteId),Boolean.class));
    }
    public void saveOrder(long user,PayRequest request,Order order,String fingerprint) {
        jdbc.update("""
                INSERT INTO meal_orders(id,user_id,quote_id,idempotency_key,fingerprint,status,total_centimes,snapshot)
                VALUES (:id,:user,:quote,:key,:fingerprint,:status,:total,CAST(:snapshot AS jsonb))
                """,Map.of("id",order.id(),"user",user,"quote",order.quoteId(),"key",request.idempotencyKey(),
                        "fingerprint",fingerprint,"status",order.status(),"total",order.totalCentimes(),"snapshot",write(order)));
    }
    public List<Order> recent(long user) {
        return jdbc.query("SELECT snapshot::text FROM meal_orders WHERE user_id=:user ORDER BY created_at DESC,id DESC LIMIT 20",
                Map.of("user",user),(rs,n)->read(rs.getString(1),Order.class));
    }
    private String write(Object value) { try { return json.writeValueAsString(value); } catch(Exception e) { throw new IllegalStateException("Cannot serialize checkout",e); } }
    private <T>T read(String value,Class<T> type) { try { return json.readValue(value,type); } catch(Exception e) { throw new IllegalStateException("Cannot read checkout",e); } }
}
