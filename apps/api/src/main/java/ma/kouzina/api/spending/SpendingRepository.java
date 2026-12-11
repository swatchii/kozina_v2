package ma.kouzina.api.spending;

import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import ma.kouzina.api.common.money.Money;
import ma.kouzina.api.spending.SpendingModels.*;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SpendingRepository {
    private final NamedParameterJdbcTemplate jdbc;
    public SpendingRepository(NamedParameterJdbcTemplate jdbc) { this.jdbc=jdbc; }
    private static final RowMapper<Receipt> MAPPER=(r,n)->new Receipt(r.getObject("id",UUID.class),r.getString("source_key"),r.getString("kind"),
            Money.of(r.getLong("amount_centimes"),r.getString("currency")),r.getBigDecimal("quantity"),r.getString("unit"),
            r.getObject("occurred_on",LocalDate.class),r.getString("description"));
    public record Stored(long householdId,Receipt receipt) { }
    public Optional<Stored> existing(long actor,UUID key) {
        return jdbc.query("SELECT * FROM household_expenses WHERE recorded_by=:actor AND idempotency_key=:key",Map.of("actor",actor,"key",key),
                (r,n)->new Stored(r.getLong("household_id"),MAPPER.mapRow(r,n))).stream().findFirst();
    }
    public void insert(long household,long actor,Purchase p,Receipt r) {
        jdbc.update("""
            INSERT INTO household_expenses(id,household_id,recorded_by,idempotency_key,source_key,kind,amount_centimes,currency,quantity,unit,occurred_on,description)
            VALUES (:id,:household,:actor,:key,:source,:kind,:amount,:currency,:quantity,:unit,:date,:description)
            ON CONFLICT (recorded_by,idempotency_key) DO NOTHING
            """,new org.springframework.jdbc.core.namedparam.MapSqlParameterSource().addValue("id",r.id()).addValue("household",household)
                .addValue("actor",actor).addValue("key",p.idempotencyKey()).addValue("source",r.sourceKey()).addValue("kind",r.kind())
                .addValue("amount",r.total().amount()).addValue("currency",r.total().currency()).addValue("quantity",r.quantity())
                .addValue("unit",r.unit()).addValue("date",r.occurredOn()).addValue("description",r.description()));
    }
    public List<Receipt> forPrefix(long household,String prefix) {
        return jdbc.query("SELECT * FROM household_expenses WHERE household_id=:household AND source_key LIKE :prefix AND voided_at IS NULL ORDER BY occurred_on,id",
                Map.of("household",household,"prefix",prefix+"%"),MAPPER);
    }
    public Optional<Stored> find(UUID id) {
        return jdbc.query("SELECT * FROM household_expenses WHERE id=:id",Map.of("id",id),
                (r,n)->new Stored(r.getLong("household_id"),MAPPER.mapRow(r,n))).stream().findFirst();
    }
    public void voidReceipt(UUID id,Instant now) {
        jdbc.update("UPDATE household_expenses SET voided_at=COALESCE(voided_at,:now) WHERE id=:id",Map.of("id",id,"now",Timestamp.from(now)));
    }
    public long spent(long household,String currency,LocalDate start,LocalDate end) {
        return jdbc.queryForObject("SELECT COALESCE(sum(amount_centimes),0) FROM household_expenses WHERE household_id=:household AND currency=:currency AND occurred_on BETWEEN :start AND :end AND voided_at IS NULL",
                Map.of("household",household,"currency",currency,"start",start,"end",end),Long.class);
    }
    public int unconfirmed(long household,LocalDate start,LocalDate end) {
        return jdbc.queryForObject("""
            SELECT count(*) FROM shopping_list_items i JOIN shopping_lists l ON l.id=i.shopping_list_id
            JOIN meal_plans p ON p.id=l.meal_plan_id
            WHERE l.household_id=:household AND i.purchased AND NOT i.removed AND p.starts_on<=:end AND p.ends_on>=:start
              AND NOT EXISTS (SELECT 1 FROM household_expenses e WHERE e.household_id=:household AND e.voided_at IS NULL
                AND e.source_key=('shopping:'||l.id||CASE WHEN i.ingredient_id IS NULL THEN ':custom:'||i.id ELSE ':ingredient:'||i.ingredient_id END))
            """,Map.of("household",household,"start",start,"end",end),Integer.class);
    }
    public Map<String,Totals> totals(List<Receipt> receipts) {
        Map<String,Totals> totals=new HashMap<>();
        for(Receipt r:receipts) totals.merge(r.sourceKey(),new Totals(r.total().amount(),r.quantity()),
                (a,b)->new Totals(Math.addExact(a.centimes(),b.centimes()),a.quantity().add(b.quantity())));
        return totals;
    }
}
