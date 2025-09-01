package br.com.sankhya.truss.corte.events;

import java.math.BigDecimal;

import br.com.sankhya.extensions.eventoprogramavel.EventoProgramavelJava;
import br.com.sankhya.jape.event.PersistenceEvent;
import br.com.sankhya.jape.event.TransactionContext;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.wrapper.JapeFactory;
import br.com.sankhya.jape.wrapper.JapeWrapper;
import br.com.sankhya.modelcore.util.DynamicEntityNames;
import br.com.sankhya.truss.corte.helper.CorteHelper;

public class IndicaLotesLib implements EventoProgramavelJava {

    @Override
    public void afterDelete(PersistenceEvent event) throws Exception {
        // TODO Auto-generated method stub

    }

    @Override
    public void afterInsert(PersistenceEvent event) throws Exception {
        // TODO Auto-generated method stub

    }

    @Override
    public void afterUpdate(PersistenceEvent event) throws Exception {
        // TODO Auto-generated method stub

    }

    @Override
    public void beforeCommit(TransactionContext tranCtx) throws Exception {
        // TODO Auto-generated method stub

    }

    @Override
    public void beforeDelete(PersistenceEvent event) throws Exception {
        // TODO Auto-generated method stub

    }

    @Override
    public void beforeInsert(PersistenceEvent event) throws Exception {
        // TODO Auto-generated method stub

    }

    @Override
    public void beforeUpdate(PersistenceEvent evt) throws Exception {
        // TODO Auto-generated method stub

        try{
            executaEvento(evt);
        } catch(Exception e){
            e.printStackTrace();
            throw new Exception( e.getMessage());
        }
    }

    private static void executaEvento(PersistenceEvent evt) throws Exception {
        JapeWrapper trnDAO = JapeFactory.dao("TopRegraNegocio");
        JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);
        DynamicVO libVO = (DynamicVO) evt.getVo();
        DynamicVO oldLibVO = (DynamicVO) evt.getOldVO();
        
        try{
            BigDecimal nunota = libVO.asBigDecimal("NUCHAVE");
            DynamicVO cabVO = cabDAO.findByPK(nunota);
            if(cabVO == null){
                return;
            }

            DynamicVO trnVO = trnDAO.findOne("NURNG = 5 AND CODTIPOPER = ?", cabVO.asBigDecimal("CODTIPOPER"));

            if(trnVO == null) {
                return;
            }

            if(oldLibVO.asTimestamp("DHLIB") == null && libVO.asTimestamp("DHLIB") != null && "N".equals(libVO.asString("REPROVADO"))){
                CorteHelper.indicaLotes(nunota, BigDecimal.ZERO);
                CorteHelper.gravaStatusPed(nunota,"4");
            } else if (oldLibVO.asTimestamp("DHLIB") == null && libVO.asTimestamp("DHLIB") != null && !"N".equals(libVO.asString("REPROVADO"))){
                CorteHelper.gravaStatusPed(nunota,"23");
            }
        } catch(Exception e) {
            e.printStackTrace();
            throw new Exception("Falha no evento Indica Lotes Lib: " + e.getMessage());
        }
    }
}





