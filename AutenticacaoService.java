package service;

@FunctionalInterface
public interface AutenticacaoService {
    boolean autenticar(String cpf, String senha);
}
