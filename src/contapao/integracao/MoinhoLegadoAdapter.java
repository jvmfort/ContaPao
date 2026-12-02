package contapao.integracao;

import java.util.Objects;

public class MoinhoLegadoAdapter implements FornecedorInsumo {

    private final ApiMoinhoLegado apiMoinhoLegado;

    public MoinhoLegadoAdapter(ApiMoinhoLegado apiMoinhoLegado) {
        this.apiMoinhoLegado = Objects.requireNonNull(apiMoinhoLegado, "API do moinho legado não pode ser nula.");
    }

    @Override
    public boolean solicitarInsumo(String insumo, int quantidade) {
        if (insumo == null || insumo.isBlank() || quantidade <= 0) {
            return false;
        }
        String resposta = apiMoinhoLegado.enviarPedidoFarinha(insumo, (double) quantidade);
        return resposta != null && resposta.startsWith("CONFIRMADO");
    }
}