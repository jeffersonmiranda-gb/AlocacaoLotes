package br.com.sankhya.truss.corte.regras;

import java.math.BigDecimal;
import java.sql.ResultSet;

import com.sankhya.util.TimeUtils;

import br.com.sankhya.extensions.regrasnegocio.ContextoRegra;
import br.com.sankhya.extensions.regrasnegocio.RegraNegocioJava;
import br.com.sankhya.jape.dao.JdbcWrapper;
import br.com.sankhya.jape.sql.NativeSql;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.wrapper.JapeFactory;
import br.com.sankhya.jape.wrapper.JapeWrapper;
import br.com.sankhya.modelcore.util.DynamicEntityNames;
import br.com.sankhya.truss.corte.helper.CorteHelper;

public class RegraConfirmacaoNota implements RegraNegocioJava {

    @Override
    public void executa(ContextoRegra ctx) throws Exception {

        BigDecimal nunota = ctx.getNunota();
        JapeWrapper parDAO = JapeFactory.dao(DynamicEntityNames.PARCEIRO);
        JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);
        JapeWrapper topDAO = JapeFactory.dao(DynamicEntityNames.TIPO_OPERACAO);

        try {

            DynamicVO cabVO = cabDAO.findByPK(nunota);
            DynamicVO topVO = topDAO.findByPK(cabVO.asBigDecimal("CODTIPOPER"), cabVO.asTimestamp("DHTIPOPER"));
            DynamicVO parVO = parDAO.findByPK(cabVO.asBigDecimal("CODPARC"));

            BigDecimal codparc = parVO.asBigDecimal("CODPARC");
            BigDecimal codemp = parVO.asBigDecimal("CODEMP");
            BigDecimal separaTerceiros = topVO.asBigDecimal("AD_LOCALSEPARACAO");
            separaTerceiros = separaTerceiros == null ? BigDecimal.ONE : separaTerceiros;
            boolean temAprovacao = temAprovacao(nunota);
            boolean exigeLote = CorteHelper.parcExigeLote(codparc).equals("S");
            boolean temControleNaoPreenchido = temControleNaoPreenchido(nunota);

            if (exigeLote && temControleNaoPreenchido) {
                throw new Exception(
                        "O país do parceiro exige lote específico. Faça o preenchimento do lote dos produtos acabados.");
            }

            if (temAprovacao) {
                gravaStatusPed(nunota, "18");
            } else {
                CorteHelper.indicaLotes(nunota, BigDecimal.ZERO);
                if (BigDecimal.valueOf(15).equals(codemp)) {
                    if (aprovaAutomatico(cabVO.asBigDecimal("CODTIPOPER")) && "A".equals(parVO.asString("AD_REGRAANALISECRED"))) {
                        gravaStatusPed(nunota, "4");
                        cabDAO.prepareToUpdateByPK(nunota)
                        .set("AD_DHAPROVACAO", TimeUtils.getNow())
                        .set("AD_DTLIBEXP", TimeUtils.getNow())
                        .update();
                    } else {
                        gravaStatusPed(nunota, "18");
                    }
                } else {
                    gravaStatusPed(nunota, "20");
                }
            }

            ctx.setSucesso(true);

        } catch (Exception e) {
            e.printStackTrace();
            ctx.setSucesso(false);
            ctx.setMensagem("Erro na regra de negócio: " + e.getMessage());
            ctx.setCodUsuLib(0);
            throw new Exception("Erro na regra de negócio: " + e.getMessage());
        }

    }

    private static boolean aprovaAutomatico(BigDecimal codtipoper) throws Exception {
        JapeWrapper paramtopDAO = JapeFactory.dao("AD_CENTRALPARAMTOP");
        DynamicVO paramtopVO = paramtopDAO.findOne("AD_CENTRALPARAMTOP = ? AND CODTIPOPER = 'S'", codtipoper);

        return paramtopVO != null;

    }

    private static boolean temAprovacao(BigDecimal nunota) throws Exception {
        JapeWrapper libDAO = JapeFactory.dao(DynamicEntityNames.LIBERACAO_LIMITE);
        DynamicVO libVO = libDAO.findOne("NUCHAVE = ? AND DHLIB IS NULL", nunota);

        if (libVO == null) {
            return false;
        }

        return true;
    }

    private static void gravaStatusPed(BigDecimal nunota, String statusped) throws Exception {
        JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);

        cabDAO.prepareToUpdateByPK(nunota)
                .set("AD_STATUSPED", statusped)
                .update();
    }

    private static boolean temControleNaoPreenchido(BigDecimal nunota) throws Exception {
        JdbcWrapper jdbc = JapeFactory.getEntityFacade().getJdbcWrapper();
        NativeSql query = new NativeSql(jdbc);

        query.setNamedParameter("P_NUNOTA", nunota);
        ResultSet r = query.executeQuery("SELECT COUNT(1) AS QTD " +
                " FROM TGFITE ITE " +
                " JOIN TGFPRO PRO ON PRO.CODPROD = ITE.CODPROD " +
                " WHERE ITE.NUNOTA = :P_NUNOTA " +
                " AND ITE.CONTROLE = ' ' " +
                " AND PRO.CODGRUPOPROD LIKE '52%' ");

        BigDecimal qtd = BigDecimal.ZERO;
        while (r.next()) {
            qtd = r.getBigDecimal("QTD");
        }

        if (qtd.compareTo(BigDecimal.ZERO) > 0) {
            return false;
        } else {
            return true;
        }

    }

}
