
package model;

public class Cliente {
    private String id;
    private String nome;
    private String cpf;
    private String telefone;
    private int idade;
    private String gmail;

    public Cliente(String id,String nome, String CPF, String telefone, int Idade, String gmail) {
        this.id = id;
        this.nome = nome;
        this.gmail = gmail;
        this.telefone = telefone;
        this.cpf = CPF;
        this.idade = Idade;

    }

    public String getId() {
        return id;
    }

    public String getNome() {
        return nome;
    }

    public String getCpf() {
        return cpf;
    }

    public String getGmail() {
        return gmail;
    }
    public String getTelefone() {
        return telefone;

    }
    public int getIdade() {
        return idade;
    }
}
