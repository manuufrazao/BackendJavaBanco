package view;

import java.io.IOException;
import java.sql.SQLException;
import persistence.FirestoreContaRepositorio;

public class Main {

    public static void main(String[] args) {
        try {
            String projectId = requiredEnvironment("FIREBASE_PROJECT_ID");
            FirestoreContaRepositorio repository =
                    new FirestoreContaRepositorio(projectId);
            repository.inicializar();
            new ServidorBanco(repository).iniciar();
        } catch (IOException | SQLException | IllegalStateException exception) {
            System.err.println("Nao foi possivel iniciar o Banquinho Manu: "
                    + exception.getMessage());
            throw new IllegalStateException("O Banquinho Manu nao iniciou.", exception);
        }
    }

    private static String requiredEnvironment(String name) {
        String value = System.getenv(name);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalStateException("Configure a variavel de ambiente " + name + ".");
        }
        return value;
    }
}