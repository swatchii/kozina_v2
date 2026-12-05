package ma.kouzina.api.common.error;

import java.util.List;

public record ApiErrorDetail(String field, String issue) {
    public static List<ApiErrorDetail> none() {
        return List.of();
    }
}
