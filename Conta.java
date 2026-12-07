
package model;

import java.math.BigDecimal;

public abstract class Conta {

    protected Long numero;
    protected Cliente cliente;
    protected BigDecimal saldo;

    public Conta(Long numero, Cliente cliente) {
        this(numero, cliente, BigDecimal.ZERO);
    }

    protected Conta(Long numero, Cliente cliente, BigDecimal saldo) {
        this.numero = numero;
        this.cliente = cliente;
        this.saldo = saldo;
    }

    public BigDecimal consultarSaldo() {
        return saldo;
    }

    public void depositar(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valor inválido");
        }

        saldo = saldo.add(valor);
    }

    public void sacar(BigDecimal valor) {
        if (valor == null || valor.compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Valor inválido");
        }

        if (saldo.compareTo(valor) < 0) {
            throw new IllegalArgumentException("Saldo insuficiente");
        }

        saldo = saldo.subtract(valor);
    }

    public Long getNumero() {
        return numero;
    }

    public Cliente getCliente() {
        return cliente;
    }
}
