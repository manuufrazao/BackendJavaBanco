
package view;

import java.util.Scanner;
import java.math.BigDecimal;
import model.Conta;

public class ConsultarSaldo {

    private Scanner scanner = new Scanner(System.in);

    public void exibir(Conta conta) {

        if (conta == null) {
            System.out.println("Conta não encontrada.");
            return;
        }

        BigDecimal saldo = conta.consultarSaldo();

        System.out.println("===== CONSULTA DE SALDO =====");
        System.out.println("Conta: " + conta.getNumero());
        System.out.println("Titular: " + conta.getCliente().getNome());
        System.out.println("Saldo disponível: R$ " + saldo);
    }
}
