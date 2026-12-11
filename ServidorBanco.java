package view;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import model.Cliente;
import model.Conta;
import model.ContaCorrente;
import persistence.ContaRepositorio;

import java.awt.Desktop;
import java.awt.GraphicsEnvironment;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Map;
import java.sql.SQLException;

public class ServidorBanco {

    private static final String BASE_URL = "http://127.0.0.1:8080";
    private final ContaRepositorio repository;
    private HttpServer server;

    public ServidorBanco(ContaRepositorio repository) {
        this.repository = repository;
    }

    public void iniciar() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 8080), 0);
        server.createContext("/api/accounts", this::handleAccounts);
        server.createContext("/", this::serveWebFile);
        server.start();

        System.out.println("Banquinho Manu disponivel em " + BASE_URL);
        abrirNavegador();
    }

    private void abrirNavegador() {
        if (!Desktop.isDesktopSupported() || GraphicsEnvironment.isHeadless()) {
            return;
        }
        try {
            Desktop.getDesktop().browse(URI.create(BASE_URL));
        } catch (IOException | UnsupportedOperationException exception) {
            System.err.println("Abra manualmente no navegador: " + BASE_URL
                    + " (" + exception.getMessage() + ")");
        }
    }

    private void handleAccounts(HttpExchange exchange) throws IOException {
        try {
            String path = exchange.getRequestURI().getPath();
            if ("/api/accounts".equals(path)) {
                if ("GET".equals(exchange.getRequestMethod())) {
                    sendJson(exchange, 200, listAccounts());
                    return;
                }
                if ("POST".equals(exchange.getRequestMethod())) {
                    Map<String, String> form = readForm(exchange);
                    sendJson(exchange, 201, createAccount(form));
                    return;
                }
                sendError(exchange, 405, "Metodo nao permitido.");
                return;
            }

            if ("POST".equals(exchange.getRequestMethod())) {
                String[] parts = path.split("/");
                if (parts.length == 5 && "api".equals(parts[1])
                        && "accounts".equals(parts[2])
                        && ("deposit".equals(parts[4]) || "withdraw".equals(parts[4]))) {
                    long number = Long.parseLong(parts[3]);
                    Map<String, String> form = readForm(exchange);
                    sendJson(exchange, 200, moveMoney(number, parts[4], form));
                    return;
                }
            }
            sendError(exchange, 404, "Rota nao encontrada.");
        } catch (NumberFormatException exception) {
            sendError(exchange, 400, "Numero ou valor invalido.");
        } catch (IllegalArgumentException exception) {
            sendError(exchange, 400, exception.getMessage());
        } catch (SQLException exception) {
            System.err.println("Falha ao acessar PostgreSQL: " + exception.getMessage());
            sendError(exchange, 500, "Nao foi possivel acessar o banco de dados.");
        }
    }

    private String listAccounts() throws SQLException {
        StringBuilder json = new StringBuilder("[");
        boolean first = true;
        for (Conta conta : repository.listar()) {
            if (!first) {
                json.append(',');
            }
            json.append(serializeAccount(conta));
            first = false;
        }
        return json.append(']').toString();
    }

    private String createAccount(Map<String, String> form) throws SQLException {
        String name = required(form, "name");
        String cpf = required(form, "cpf");
        String phone = required(form, "phone");
        String email = required(form, "email");
        int age = Integer.parseInt(required(form, "age"));
        long number = Long.parseLong(required(form, "number"));

        if (age <= 0 || age > 120 || number <= 0) {
            throw new IllegalArgumentException(
                    "Informe uma idade de 1 a 120 anos e um numero de conta maior que zero.");
        }
        if (name.length() > 100 || cpf.length() > 20 || phone.length() > 30
                || email.length() > 120) {
            throw new IllegalArgumentException("Um ou mais campos excedem o limite permitido.");
        }
        Cliente cliente = new Cliente(cpf, name, cpf, phone, age, email);
        return serializeAccount(repository.criar(number, cliente));
    }

    private String moveMoney(long number, String operation, Map<String, String> form)
            throws SQLException {
        String rawAmount = required(form, "amount").trim().replace(',', '.');
        BigDecimal amount = new BigDecimal(rawAmount);
        if (amount.stripTrailingZeros().scale() > 2) {
            throw new IllegalArgumentException("O valor pode ter no maximo duas casas decimais.");
        }
        return serializeAccount(
                repository.movimentar(number, amount, "deposit".equals(operation)));
    }

    private String serializeAccount(Conta conta) {
        StringBuilder json = new StringBuilder("{");
        json.append("\"number\":").append(conta.getNumero()).append(',');
        json.append("\"name\":\"").append(escapeJson(conta.getCliente().getNome())).append("\",");
        json.append("\"cpf\":\"").append(escapeJson(conta.getCliente().getCpf())).append("\",");
        json.append("\"phone\":\"").append(escapeJson(conta.getCliente().getTelefone())).append("\",");
        json.append("\"email\":\"").append(escapeJson(conta.getCliente().getGmail())).append("\",");
        json.append("\"age\":").append(conta.getCliente().getIdade()).append(',');
        json.append("\"balance\":\"").append(conta.consultarSaldo().toPlainString()).append("\"");
        if (conta instanceof ContaCorrente) {
            json.append(",\"limit\":\"")
                    .append(((ContaCorrente) conta).getLimiteChequeEspecial().toPlainString())
                    .append("\"");
        }
        return json.append('}').toString();
    }

    private void serveWebFile(HttpExchange exchange) throws IOException {
        if (!"GET".equals(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Metodo nao permitido.", "text/plain; charset=utf-8");
            return;
        }

        String path = exchange.getRequestURI().getPath();
        String filename;
        String contentType;
        if ("/".equals(path) || "/index.html".equals(path)) {
            filename = "index.html";
            contentType = "text/html; charset=utf-8";
        } else if ("/styles.css".equals(path)) {
            filename = "styles.css";
            contentType = "text/css; charset=utf-8";
        } else if ("/app.js".equals(path)) {
            filename = "app.js";
            contentType = "text/javascript; charset=utf-8";
        } else {
            sendText(exchange, 404, "Arquivo nao encontrado.", "text/plain; charset=utf-8");
            return;
        }

        byte[] content;
        try (InputStream resource = getClass().getClassLoader()
                .getResourceAsStream("web/" + filename)) {
            if (resource == null) {
                sendText(exchange, 404, "Interface web nao encontrada no pacote.",
                        "text/plain; charset=utf-8");
                return;
            }
            content = resource.readAllBytes();
        }
        if (content.length == 0) {
            sendText(exchange, 404, "Interface web nao encontrada na pasta web.", "text/plain; charset=utf-8");
            return;
        }
        addSecurityHeaders(exchange);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-cache");
        exchange.sendResponseHeaders(200, content.length);
        exchange.getResponseBody().write(content);
        exchange.close();
    }

    private Map<String, String> readForm(HttpExchange exchange) throws IOException {
        byte[] body;
        try (InputStream input = exchange.getRequestBody();
             ByteArrayOutputStream output = new ByteArrayOutputStream()) {
            byte[] buffer = new byte[4096];
            int total = 0;
            int read;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > 65536) {
                    throw new IllegalArgumentException("Formulario muito grande.");
                }
                output.write(buffer, 0, read);
            }
            body = output.toByteArray();
        }

        Map<String, String> values = new LinkedHashMap<>();
        String encodedForm = new String(body, StandardCharsets.UTF_8);
        for (String pair : encodedForm.split("&")) {
            if (pair.isEmpty()) {
                continue;
            }
            int separator = pair.indexOf('=');
            String key = separator < 0 ? pair : pair.substring(0, separator);
            String value = separator < 0 ? "" : pair.substring(separator + 1);
            values.put(decode(key), decode(value));
        }
        return values;
    }

    private String required(Map<String, String> form, String key) {
        String value = form.get(key);
        if (value == null || value.trim().isEmpty()) {
            throw new IllegalArgumentException("O campo " + key + " e obrigatorio.");
        }
        return value.trim();
    }

    private String decode(String value) {
        return URLDecoder.decode(value, StandardCharsets.UTF_8);
    }

    private String escapeJson(String value) {
        StringBuilder escaped = new StringBuilder();
        for (int index = 0; index < value.length(); index++) {
            char character = value.charAt(index);
            switch (character) {
                case '"':
                    escaped.append("\\\"");
                    break;
                case '\\':
                    escaped.append("\\\\");
                    break;
                case '\b':
                    escaped.append("\\b");
                    break;
                case '\f':
                    escaped.append("\\f");
                    break;
                case '\n':
                    escaped.append("\\n");
                    break;
                case '\r':
                    escaped.append("\\r");
                    break;
                case '\t':
                    escaped.append("\\t");
                    break;
                default:
                    if (character < 0x20) {
                        escaped.append(String.format("\\u%04x", (int) character));
                    } else {
                        escaped.append(character);
                    }
            }
        }
        return escaped.toString();
    }

    private void sendError(HttpExchange exchange, int status, String message) throws IOException {
        sendJson(exchange, status, "{\"error\":\"" + escapeJson(message) + "\"}");
    }

    private void sendJson(HttpExchange exchange, int status, String body) throws IOException {
        sendText(exchange, status, body, "application/json; charset=utf-8");
    }

    private void sendText(HttpExchange exchange, int status, String body, String contentType)
            throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        addSecurityHeaders(exchange);
        exchange.getResponseHeaders().set("Content-Type", contentType);
        exchange.getResponseHeaders().set("Cache-Control", "no-store");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
        exchange.close();
    }

    private void addSecurityHeaders(HttpExchange exchange) {
        exchange.getResponseHeaders().set("X-Content-Type-Options", "nosniff");
        exchange.getResponseHeaders().set("X-Frame-Options", "DENY");
        exchange.getResponseHeaders().set("Referrer-Policy", "no-referrer");
        exchange.getResponseHeaders().set(
                "Content-Security-Policy",
                "default-src 'self'; script-src 'self'; style-src 'self'; "
                        + "img-src 'self' data:; connect-src 'self'; object-src 'none'; "
                        + "base-uri 'self'; form-action 'self'; frame-ancestors 'none'");
        exchange.getResponseHeaders().set(
                "Permissions-Policy", "camera=(), microphone=(), geolocation=()");
    }
}
