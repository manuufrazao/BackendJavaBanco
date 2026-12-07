package persistence;

import model.Cliente;
import model.Conta;

import java.math.BigDecimal;
import java.sql.SQLException;
import java.util.List;

public interface ContaRepositorio {
    void inicializar() throws SQLException;

    List<Conta> listar() throws SQLException;

    Conta criar(Long numero, Cliente cliente) throws SQLException;

    Conta movimentar(Long numero, BigDecimal valor, boolean deposito) throws SQLException;
}
