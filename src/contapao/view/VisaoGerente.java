package contapao.view;

import contapao.acesso.PerfilAcesso;
import contapao.expedicao.SituacaoSolicitacao;
import contapao.expedicao.StatusCiclo;
import contapao.fachada.ReposicaoPadariaFacade;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class VisaoGerente {

    public record Resultado(String mensagem, List<Object[]> linhas) {
    }

    private VisaoGerente() {
    }

    public static Resultado consultar(ReposicaoPadariaFacade fachada, PerfilAcesso perfil,
                                      int cicloId, String insumo) {
        StatusCiclo estado;
        try {
            estado = fachada.consultarEstadoCiclo(cicloId);
        } catch (IllegalArgumentException cicloInexistente) {
            return new Resultado("O ciclo " + cicloId + " não existe.", List.of());
        }

        Map<String, Integer> solicitacoes = fachada.consultarSolicitacoes(perfil, cicloId, insumo);
        Map<String, SituacaoSolicitacao> situacoes = fachada.consultarSituacoesSolicitacoes(perfil, cicloId, insumo);
        Map<String, Integer> atendimentos = fachada.consultarAtendimentos(perfil, cicloId, insumo);

        Set<String> unidades = new LinkedHashSet<>(solicitacoes.keySet());
        unidades.addAll(atendimentos.keySet());

        List<Object[]> linhas = new ArrayList<>();
        int totalSolicitado = 0;
        int totalAtendido = 0;
        boolean temAtendimento = false;

        for (String unidade : unidades) {
            Integer sol = solicitacoes.get(unidade);
            Integer atd = atendimentos.get(unidade);
            SituacaoSolicitacao sit = situacoes.get(unidade);
            linhas.add(new Object[]{
                    unidade,
                    sol != null ? sol : "—",
                    atd != null ? atd : "—",
                    sit != null ? sit.name() : "—"
            });
            if (sol != null) totalSolicitado += sol;
            if (atd != null) {
                totalAtendido += atd;
                temAtendimento = true;
            }
        }

        if (temAtendimento) {
            return new Resultado("Sua padaria recebeu " + totalAtendido + " de " + insumo + " no ciclo " + cicloId + ".", linhas);
        }

        if (estado == StatusCiclo.ABERTO) {
            String msg = linhas.isEmpty()
                    ? "Ciclo " + cicloId + " ABERTO: informe a quantidade acima e envie a solicitação da sua padaria."
                    : "Ciclo " + cicloId + " ABERTO: solicitação registrada (" + totalSolicitado + " de " + insumo
                      + "). Você pode atualizar até o encerramento.";
            return new Resultado(msg, linhas);
        }

        if (estado == StatusCiclo.ENCERRADO) {
            return new Resultado("Ciclo " + cicloId + " ENCERRADO: aguardando o Contador confirmar a distribuição.", linhas);
        }

        return new Resultado("Não há atendimento da sua padaria para \"" + insumo + "\" no ciclo " + cicloId
                + ". Confira o insumo selecionado.", List.of());
    }
}