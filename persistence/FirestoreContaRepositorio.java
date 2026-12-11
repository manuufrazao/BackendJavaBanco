package persistence;

import com.google.api.core.ApiFuture;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.cloud.firestore.DocumentReference;
import com.google.cloud.firestore.DocumentSnapshot;
import com.google.cloud.firestore.FieldValue;
import com.google.cloud.firestore.Firestore;
import com.google.cloud.firestore.QuerySnapshot;
import com.google.cloud.firestore.Transaction;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.cloud.FirestoreClient;
import model.Cliente;
import model.Conta;
import model.ContaCorrente;

import java.io.IOException;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutionException;

public class FirestoreContaRepositorio implements ContaRepositorio {

    private static final String ACCOUNTS_COLLECTION = "accounts";
    private static final String CLIENTS_COLLECTION = "clients";
    private static final BigDecimal DEFAULT_OVERDRAFT_LIMIT = new BigDecimal("500.00");

    private final Firestore firestore;

    public FirestoreContaRepositorio(String projectId) throws IOException {
        if (projectId == null || projectId.isBlank()) {
            throw new IllegalArgumentException("FIREBASE_PROJECT_ID e obrigatorio.");
        }

        FirebaseOptions options = FirebaseOptions.builder()
                .setCredentials(GoogleCredentials.getApplicationDefault())
                .setProjectId(projectId)
                .build();
        FirebaseApp app = FirebaseApp.initializeApp(options);
        firestore = FirestoreClient.getFirestore(app);
    }

    @Override
    public void inicializar() throws SQLException {
        aguardar(firestore.collection(ACCOUNTS_COLLECTION).limit(1).get(),
                "Nao foi possivel conectar ao Cloud Firestore.");
    }

    @Override
    public List<Conta> listar() throws SQLException {
        QuerySnapshot snapshot = aguardar(
                firestore.collection(ACCOUNTS_COLLECTION).orderBy("number").get(),
                "Nao foi possivel listar as contas.");
        List<Conta> contas = new ArrayList<>();
        for (DocumentSnapshot document : snapshot.getDocuments()) {
            contas.add(mapearConta(document));
        }
        return contas;
    }

    @Override
    public Conta criar(Long numero, Cliente cliente) throws SQLException {
        if (numero == null || numero <= 0 || cliente == null) {
            throw new IllegalArgumentException("Dados da conta invalidos.");
        }

        DocumentReference accountRef = firestore.collection(ACCOUNTS_COLLECTION)
                .document(numero.toString());
        DocumentReference clientRef = firestore.collection(CLIENTS_COLLECTION)
                .document(chaveCliente(cliente.getCpf()));

        Boolean criada = executarTransacao(transaction -> {
            DocumentSnapshot existingAccount = transaction.get(accountRef).get();
            if (existingAccount.exists()) {
                return false;
            }

            transaction.set(clientRef, mapearCliente(cliente));
            transaction.set(accountRef, mapearNovaConta(numero, cliente));
            return true;
        }, "Nao foi possivel criar a conta.");

        if (!criada) {
            throw new IllegalArgumentException("Ja existe uma conta com esse numero.");
        }
        return new ContaCorrente(numero, cliente);
    }

    @Override
    public Conta movimentar(Long numero, BigDecimal valor, boolean deposito)
            throws SQLException {
        if (numero == null || numero <= 0 || valor == null
                || valor.compareTo(BigDecimal.ZERO) <= 0
                || valor.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Numero ou valor invalido.");
        }

        DocumentReference accountRef = firestore.collection(ACCOUNTS_COLLECTION)
                .document(numero.toString());
        DocumentReference movementRef = accountRef.collection("movimentacoes").document();

        ContaCorrente conta = executarTransacao(transaction -> {
            DocumentSnapshot snapshot = transaction.get(accountRef).get();
            if (!snapshot.exists()) {
                return null;
            }

            ContaCorrente atual = mapearConta(snapshot);
            if (deposito) {
                atual.depositar(valor);
            } else {
                atual.sacar(valor);
            }

            transaction.update(accountRef, "balance", atual.consultarSaldo().toPlainString());

            Map<String, Object> movement = new HashMap<>();
            movement.put("type", deposito ? "DEPOSITO" : "SAQUE");
            movement.put("amount", valor.toPlainString());
            movement.put("createdAt", FieldValue.serverTimestamp());
            transaction.set(movementRef, movement);
            return atual;
        }, "Nao foi possivel registrar a movimentacao.");

        if (conta == null) {
            throw new IllegalArgumentException("Conta nao encontrada.");
        }
        return conta;
    }

    private Map<String, Object> mapearCliente(Cliente cliente) {
        Map<String, Object> data = new HashMap<>();
        data.put("cpf", cliente.getCpf());
        data.put("nome", cliente.getNome());
        data.put("telefone", cliente.getTelefone());
        data.put("idade", cliente.getIdade());
        data.put("email", cliente.getGmail());
        return data;
    }

    private Map<String, Object> mapearNovaConta(Long numero, Cliente cliente) {
        Map<String, Object> data = new HashMap<>();
        data.put("number", numero);
        data.put("cpf", cliente.getCpf());
        data.put("name", cliente.getNome());
        data.put("phone", cliente.getTelefone());
        data.put("age", cliente.getIdade());
        data.put("email", cliente.getGmail());
        data.put("balance", BigDecimal.ZERO.toPlainString());
        data.put("limit", DEFAULT_OVERDRAFT_LIMIT.toPlainString());
        data.put("createdAt", FieldValue.serverTimestamp());
        return data;
    }

    private ContaCorrente mapearConta(DocumentSnapshot document) throws SQLException {
        Long numero = document.getLong("number");
        Long idade = document.getLong("age");
        String cpf = document.getString("cpf");
        String nome = document.getString("name");
        String telefone = document.getString("phone");
        String email = document.getString("email");
        String saldo = document.getString("balance");
        String limite = document.getString("limit");

        if (numero == null || idade == null || cpf == null || nome == null
                || telefone == null || email == null || saldo == null || limite == null) {
            throw new SQLException("Documento de conta invalido no Cloud Firestore.");
        }

        try {
            Cliente cliente = new Cliente(cpf, nome, cpf, telefone, idade.intValue(), email);
            return new ContaCorrente(
                    numero,
                    cliente,
                    new BigDecimal(saldo),
                    new BigDecimal(limite));
        } catch (NumberFormatException exception) {
            throw new SQLException("Saldo ou limite invalido no Cloud Firestore.", exception);
        }
    }

    private String chaveCliente(String cpf) {
        if (cpf == null || cpf.isBlank()) {
            throw new IllegalArgumentException("CPF obrigatorio.");
        }
        return Base64.getUrlEncoder().withoutPadding()
                .encodeToString(cpf.getBytes(StandardCharsets.UTF_8));
    }

    private <T> T aguardar(ApiFuture<T> future, String mensagem) throws SQLException {
        try {
            return future.get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SQLException(mensagem, exception);
        } catch (ExecutionException exception) {
            throw erroBanco(mensagem, exception);
        }
    }

    private <T> T executarTransacao(Transaction.Function<T> operation, String mensagem)
            throws SQLException {
        try {
            return firestore.runTransaction(operation).get();
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SQLException(mensagem, exception);
        } catch (ExecutionException exception) {
            throw erroBanco(mensagem, exception);
        }
    }

    private SQLException erroBanco(String mensagem, ExecutionException exception) {
        Throwable cause = exception.getCause();
        for (Throwable current = cause; current != null; current = current.getCause()) {
            if (current instanceof IllegalArgumentException) {
                throw (IllegalArgumentException) current;
            }
        }
        return new SQLException(mensagem, cause == null ? exception : cause);
    }
}
