package ma.kouzina.api.common.money;

import java.text.DecimalFormat;
import java.text.DecimalFormatSymbols;
import java.util.Locale;

/**
 * Money value object. Amounts are integer centimes (1 unit = 100 centimes) to avoid floating point drift.
 */
public record Money(long amount, String currency) {

    public static final Money ZERO = new Money(0L, "MAD");

    public static Money of(long amountCentimes, String currency) {
        return new Money(amountCentimes, currency);
    }

    public static Money of(long amountCentimes) {
        return new Money(amountCentimes, "MAD");
    }

    public long amount() {
        return amount;
    }

    public String currency() {
        return currency;
    }

    public boolean isZero() {
        return amount == 0L;
    }

    public Money plus(Money other) {
        return new Money(amount + other.amount, currency);
    }

    public Money minus(Money other) {
        return new Money(amount - other.amount, currency);
    }

    public Money abs() {
        return new Money(Math.abs(amount), currency);
    }

    /** Human readable representation, e.g. "1 000,00 MAD". */
    public String display() {
        DecimalFormat format = new DecimalFormat("#,##0.00", DecimalFormatSymbols.getInstance(Locale.FRENCH));
        return format.format(amount / 100.0) + " " + currency;
    }
}
