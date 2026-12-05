import java.sql.*;

public class CreateDatabase {
    public static void main(String[] args) throws Exception {
        String name = args.length > 0 ? args[0] : "kouzina";
        if (!name.matches("[a-z_][a-z0-9_]*")) {
            throw new IllegalArgumentException("unsafe database name: " + name);
        }
        String url = System.getenv().getOrDefault("PG_ADMIN_URL", "jdbc:postgresql://localhost:5432/postgres");
        String user = System.getenv().getOrDefault("PG_USER", "kouzina");
        String password = System.getenv().getOrDefault("PG_PASSWORD", "kouzina_dev_password");
        try (Connection connection = DriverManager.getConnection(url, user, password);
                Statement statement = connection.createStatement()) {
            ResultSet rs = statement.executeQuery("select 1 from pg_database where datname = '" + name + "'");
            if (!rs.next()) {
                statement.executeUpdate("create database " + name);
                System.out.println("created database " + name);
            } else {
                System.out.println("database " + name + " already exists");
            }
        }
    }
}
