package view;

import java.io.IOException;
import java.sql.SQLException;
import persistence.PostgresContaRepositorio;

public class Main {

    public static void main(String[] args) {
        try {
            String url = environmentOrDefault(
                    "BANK_DB_URL", "jdbc:postgresql://localhost:5432/banco_digital");
            String username = requiredEnvironment("BANK_DB_USER");
            String password = requiredEnvironment("BANK_DB_PASSWORD");

            PostgresContaRepositorio repository =
                    new PostgresContaRepositorio(url, username, password);
            repository.inicializar();
            new ServidorBanco(repository).iniciar();
        } catch (IOException | SQLException | IllegalStateException exception) {
            System.err.println("Nao foi possivel iniciar o Banco Digital: "
                    + exception.getMessage());
            throw new IllegalStateException("O Banco Digital nao iniciou.", exception);
        }
    }

    private static String environmentOrDefault(String name, String defaultValue) {
        String value = System.getenv(name);
        return value == null || value.trim().isEmpty() ? defaultValue : value.trim();
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("Configure a variavel de ambiente " + name + ".");
        }
        return value;
    }
}