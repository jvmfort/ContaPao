package contapao.app;

import contapao.persistencia.RepositorioReposicao;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

public final class InicializadorDemonstracao {

    private static final int CICLO_PADRAO = 1;
    private static final String ARQUIVO_PADRAO = "padaria.db";

    public static final Map<String, Integer> ESTOQUE_INICIAL = criarEstoqueInicial();

    private InicializadorDemonstracao() {
    }

    private static Map<String, Integer> criarEstoqueInicial() {
        Map<String, Integer> m = new LinkedHashMap<>();
        m.put("Farinha de Trigo 50kg", 100);
        m.put("Fermento Biológico 500g", 80);
        m.put("Açúcar Cristal 25kg", 60);
        m.put("Sal Refinado 25kg", 50);
        m.put("Margarina Folhada 15kg", 40);
        m.put("Leite em Pó Integral 10kg", 35);
        m.put("Melhorador de Farinha 10kg", 30);
        m.put("Ovos Bandeja 30un", 90);
        return Map.copyOf(m);
    }

    public static String caminhoBanco() {
        return caminhoBanco(ARQUIVO_PADRAO);
    }

    public static String caminhoBanco(String nomeArquivo) {
        Path pasta = Path.of(System.getProperty("user.home"), ".contapao");
        try {
            Files.createDirectories(pasta);
        } catch (IOException e) {
            throw new UncheckedIOException("Não foi possível criar a pasta do banco: " + pasta, e);
        }
        return pasta.resolve(nomeArquivo).toString();
    }

    public static void prepararSeNecessario(RepositorioReposicao repositorio) {
        for (Map.Entry<String, Integer> item : ESTOQUE_INICIAL.entrySet()) {
            try {
                repositorio.consultarSaldoCentral(item.getKey());
            } catch (IllegalArgumentException insumoAusente) {
                repositorio.cadastrarEstoque(item.getKey(), item.getValue());
            }
        }
        try {
            repositorio.consultarEstadoCiclo(CICLO_PADRAO);
        } catch (IllegalArgumentException cicloAusente) {
            repositorio.criarCiclo(CICLO_PADRAO);
        }
    }
}