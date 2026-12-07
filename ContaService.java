
package service;

import model.Cliente;
import model.Conta;
import model.ContaCorrente;
import java.util.ArrayList;
import java.util.List;

public class ContaService {

    private List<Conta> contas = new ArrayList<>();

    public ContaCorrente criarContaCorrente(Long numero, Cliente cliente) {

        if (cliente == null) {
            throw new IllegalArgumentException("Cliente inválido");
        }

        for (Conta conta : contas) {
            if (conta.getNumero().equals(numero)) {
                throw new IllegalArgumentException("Número de conta já cadastrado");
            }
        }

        ContaCorrente novaConta = new ContaCorrente(numero, cliente);

        contas.add(novaConta);

        return novaConta;
    }

    public List<Conta> listarContas() {
        return contas;
    }
}
