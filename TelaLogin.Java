
package view;

import java.util.Scanner;
import service.AutenticacaoService;

public class TelaLogin {

    private Scanner scanner = new Scanner(System.in);
    private AutenticacaoService autenticacaoService;

    public TelaLogin(AutenticacaoService autenticacaoService) {
        this.autenticacaoService = autenticacaoService;
    }

    public void exibir() {

        System.out.println("===== SISTEMA BANCARIO =====");
        System.out.println("LOGIN");

        System.out.print("CPF: ");
        String cpf = scanner.nextLine();

        System.out.print("Senha: ");
        String senha = scanner.nextLine();

        boolean autenticado = autenticacaoService.autenticar(cpf, senha);

        if (autenticado) {
            System.out.println("Login realizado com sucesso!");
        } else {
            System.out.println("CPF ou senha inválidos.");
        }
    }
}
