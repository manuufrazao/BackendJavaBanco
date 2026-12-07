package persistence;

import model.Cliente;
import model.Conta;
import model.ContaCorrente;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

public class PostgresContaRepositorio implements ContaRepositorio {

    private static final String ACCOUNT_QUERY =
            "SELECT a.numero, c.cpf, c.nome, c.telefone, c.idade, c.email, "
                    + "a.saldo, a.limite_cheque_especial "
                    + "FROM contas a JOIN clientes c ON c.cpf = a.cpf";

    private final String url;
    private final String username;
    private final String password;

    public PostgresContaRepositorio(String url, String username, String password) {
        this.url = url;
        this.username = username;
        this.password = password;
    }

    @Override
    public void inicializar() throws SQLException {
        try (Connection connection = conectar();
             Statement statement = connection.createStatement()) {
            statement.execute("CREATE TABLE IF NOT EXISTS clientes ("
                    + "cpf VARCHAR(20) PRIMARY KEY,"
                    + "nome VARCHAR(100) NOT NULL,"
                    + "telefone VARCHAR(30) NOT NULL,"
                    + "idade INTEGER NOT NULL CHECK (idade > 0),"
                    + "email VARCHAR(120) NOT NULL)");
            statement.execute("CREATE TABLE IF NOT EXISTS contas ("
                    + "numero BIGINT PRIMARY KEY,"
                    + "cpf VARCHAR(20) NOT NULL REFERENCES clientes(cpf),"
                    + "saldo NUMERIC(18, 2) NOT NULL DEFAULT 0 CHECK (saldo >= 0),"
                    + "limite_cheque_especial NUMERIC(18, 2) NOT NULL DEFAULT 500.00,"
                    + "criada_em TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)");
            statement.execute("CREATE INDEX IF NOT EXISTS idx_contas_cpf ON contas(cpf)");
            statement.execute("CREATE TABLE IF NOT EXISTS movimentacoes ("
                    + "id BIGSERIAL PRIMARY KEY,"
                    + "numero_conta BIGINT NOT NULL REFERENCES contas(numero),"
                    + "tipo VARCHAR(10) NOT NULL CHECK (tipo IN ('DEPOSITO', 'SAQUE')),"
                    + "valor NUMERIC(18, 2) NOT NULL CHECK (valor > 0),"
                    + "criada_em TIMESTAMPTZ NOT NULL DEFAULT CURRENT_TIMESTAMP)");
        }
    }

    @Override
    public List<Conta> listar() throws SQLException {
        List<Conta> contas = new ArrayList<>();
        try (Connection connection = conectar();
             PreparedStatement statement = connection.prepareStatement(
                     ACCOUNT_QUERY + " ORDER BY a.numero");
             ResultSet resultSet = statement.executeQuery()) {
            while (resultSet.next()) {
                contas.add(mapearConta(resultSet));
            }
        }
        return contas;
    }

    @Override
    public Conta criar(Long numero, Cliente cliente) throws SQLException {
        if (numero == null || numero <= 0 || cliente == null) {
            throw new IllegalArgumentException("Dados da conta invalidos.");
        }

        try (Connection connection = conectar()) {
            connection.setAutoCommit(false);
            try {
                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO clientes (cpf, nome, telefone, idade, email) "
                                + "VALUES (?, ?, ?, ?, ?) "
                                + "ON CONFLICT (cpf) DO UPDATE SET nome = EXCLUDED.nome, "
                                + "telefone = EXCLUDED.telefone, idade = EXCLUDED.idade, "
                                + "email = EXCLUDED.email")) {
                    statement.setString(1, cliente.getCpf());
                    statement.setString(2, cliente.getNome());
                    statement.setString(3, cliente.getTelefone());
                    statement.setInt(4, cliente.getIdade());
                    statement.setString(5, cliente.getGmail());
                    statement.executeUpdate();
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO contas (numero, cpf) VALUES (?, ?)")) {
                    statement.setLong(1, numero);
                    statement.setString(2, cliente.getCpf());
                    statement.executeUpdate();
                }

                connection.commit();
                return new ContaCorrente(numero, cliente);
            } catch (SQLException exception) {
                rollback(connection, exception);
                if ("23505".equals(exception.getSQLState())) {
                    throw new IllegalArgumentException("Ja existe uma conta com esse numero.");
                }
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    @Override
    public Conta movimentar(Long numero, BigDecimal valor, boolean deposito) throws SQLException {
        if (numero == null || valor == null || valor.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("Numero ou valor invalido.");
        }

        try (Connection connection = conectar()) {
            connection.setAutoCommit(false);
            try {
                ContaCorrente conta = buscarParaAtualizacao(connection, numero);
                if (conta == null) {
                    throw new IllegalArgumentException("Conta nao encontrada.");
                }

                if (deposito) {
                    conta.depositar(valor);
                } else {
                    conta.sacar(valor);
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "UPDATE contas SET saldo = ? WHERE numero = ?")) {
                    statement.setBigDecimal(1, conta.consultarSaldo());
                    statement.setLong(2, numero);
                    statement.executeUpdate();
                }

                try (PreparedStatement statement = connection.prepareStatement(
                        "INSERT INTO movimentacoes (numero_conta, tipo, valor) VALUES (?, ?, ?)")) {
                    statement.setLong(1, numero);
                    statement.setString(2, deposito ? "DEPOSITO" : "SAQUE");
                    statement.setBigDecimal(3, valor);
                    statement.executeUpdate();
                }

                connection.commit();
                return conta;
            } catch (SQLException exception) {
                rollback(connection, exception);
                throw exception;
            } catch (RuntimeException exception) {
                rollback(connection, exception);
                throw exception;
            }
        }
    }

    private ContaCorrente buscarParaAtualizacao(Connection connection, Long numero)
            throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(
                ACCOUNT_QUERY + " WHERE a.numero = ? FOR UPDATE OF a")) {
            statement.setLong(1, numero);
            try (ResultSet resultSet = statement.executeQuery()) {
                return resultSet.next() ? mapearConta(resultSet) : null;
            }
        }
    }

    private ContaCorrente mapearConta(ResultSet resultSet) throws SQLException {
        String cpf = resultSet.getString("cpf");
        Cliente cliente = new Cliente(
                cpf,
                resultSet.getString("nome"),
                cpf,
                resultSet.getString("telefone"),
                resultSet.getInt("idade"),
                resultSet.getString("email"));
        return new ContaCorrente(
                resultSet.getLong("numero"),
                cliente,
                resultSet.getBigDecimal("saldo"),
                resultSet.getBigDecimal("limite_cheque_especial"));
    }

    private Connection conectar() throws SQLException {
        return DriverManager.getConnection(url, username, password);
    }

    private void rollback(Connection connection, Exception originalException) {
        try {
            connection.rollback();
        } catch (SQLException rollbackException) {
            originalException.addSuppressed(rollbackException);
        }
    }
}
