
package model;
import java.math.BigDecimal;

public class ContaCorrente extends Conta {

    private BigDecimal limiteChequeEspecial;

    public ContaCorrente(Long numero, Cliente cliente) {
        this(numero, cliente, BigDecimal.ZERO, new BigDecimal("500.00"));
    }

    public ContaCorrente(Long numero, Cliente cliente, BigDecimal saldo,
                         BigDecimal limiteChequeEspecial) {
        super(numero, cliente, saldo);
        this.limiteChequeEspecial = limiteChequeEspecial;
    }

    public BigDecimal getLimiteChequeEspecial() {
        return limiteChequeEspecial;
    }
}
