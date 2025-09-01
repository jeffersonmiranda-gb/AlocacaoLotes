package br.com.sankhya.truss.corte.events;

import java.math.BigDecimal;

import br.com.sankhya.extensions.eventoprogramavel.EventoProgramavelJava;
import br.com.sankhya.jape.EntityFacade;
import br.com.sankhya.jape.core.JapeSession;
import br.com.sankhya.jape.dao.JdbcWrapper;
import br.com.sankhya.jape.event.PersistenceEvent;
import br.com.sankhya.jape.event.TransactionContext;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.wrapper.JapeFactory;
import br.com.sankhya.jape.wrapper.JapeWrapper;
import br.com.sankhya.modelcore.util.DynamicEntityNames;
import br.com.sankhya.modelcore.util.EntityFacadeFactory;
import br.com.sankhya.truss.corte.helper.CorteHelper;

public class IndicaLotesIte implements EventoProgramavelJava {

    @Override
    public void afterDelete(PersistenceEvent event) throws Exception {
        
    }

    @Override
    public void afterInsert(PersistenceEvent event) throws Exception {
        try{
            if(!"true".equals(JapeSession.getPropertyAsString("br.com.sankhya.truss.indicandolotesite"))){
                executaEvento(event);
            }
        } catch(Exception e) {
            e.printStackTrace();
            throw new RuntimeException(e.getMessage());
        }
    }

    @Override
    public void afterUpdate(PersistenceEvent event) throws Exception {
       
    }

    @Override
    public void beforeCommit(TransactionContext tranCtx) throws Exception {
        
    }

    @Override
    public void beforeDelete(PersistenceEvent event) throws Exception {
        
    }

    @Override
    public void beforeInsert(PersistenceEvent event) throws Exception {
        
    }

    @Override
    public void beforeUpdate(PersistenceEvent event) throws Exception {
        
    }

    private static void executaEvento(PersistenceEvent evt) throws Exception {
        JapeWrapper trnDAO = JapeFactory.dao("TopRegraNegocio");
        JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);
        JapeWrapper iteDAO = JapeFactory.dao(DynamicEntityNames.ITEM_NOTA);
        JapeWrapper topDAO = JapeFactory.dao(DynamicEntityNames.TIPO_OPERACAO);
        JapeWrapper parDAO = JapeFactory.dao(DynamicEntityNames.PARCEIRO);
        JapeWrapper qualNBloqDAO = JapeFactory.dao("AD_QUALIDADENBLOQUEIA");
        DynamicVO itVO = (DynamicVO) evt.getVo();
        EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();

        JapeSession.putProperty("br.com.sankhya.truss.indicandolotesite", "true");

        try {
			
            BigDecimal nunota = itVO.asBigDecimal("NUNOTA");
            DynamicVO cabVO = cabDAO.findByPK(nunota);
            DynamicVO topVO = topDAO.findByPK(cabVO.asBigDecimal("CODTIPOPER"), cabVO.asTimestamp("DHTIPOPER"));
            String validaQtdMinima = "S".equals(topVO.asString("AD_VALIDAQTDMIN")) ? "S" : "N";
            DynamicVO trnVO = trnDAO.findOne("NURNG = 5 AND CODTIPOPER = ?", cabVO.asBigDecimal("CODTIPOPER"));

            if(trnVO == null || !"S".equals(validaQtdMinima)) {
                return;
            }

			CorteHelper.indicaLotes(itVO.asBigDecimal("NUNOTA"), itVO.asBigDecimal("SEQUENCIA"));
			/*
            BigDecimal localSeparacao = topVO.asBigDecimal("AD_LOCALSEPARACAO");
            DynamicVO parVO = parDAO.findByPK(cabVO.asBigDecimal("CODPARC"));
            BigDecimal shelfLife = parVO.asBigDecimal("AD_SHELFLIFE");
            DynamicVO qualNBloqVO = qualNBloqDAO.findOne("CODTIPOPER = ?", cabVO.asBigDecimal("CODTIPOPER"));


            cabDAO.prepareToUpdate(cabVO)
					.set("AD_DESCONSCORTE", "S")
					.update();
			String sql = "";
			if (BigDecimal.valueOf(2).equals(localSeparacao)) {
				sql = "WITH DadosComLinha AS ( "
						+ " SELECT "
						+ "t.* "
						+ "FROM "
						+ "AD_VW_QUEBRALOTE t "
						+ "  WHERE "
						+ "	    NUNOTA = :P_NUNOTA AND CODPROD = :P_CODPROD "
						+ "	    AND CODPARC > 0 "
						+ "	    AND ESTOQUE > 0 "
						+ "	    AND t.qtd_acumulada > 0 "
						+ "	) "
						+ "	SELECT "
						+ "       ROW_NUMBER() OVER (PARTITION BY SEQUENCIA ORDER BY SEQUENCIA, QTD_ACUMULADA) AS LINHA, "
						+ "	  da.* "
						+ "	FROM "
						+ "	  DadosComLinha DA WHERE (DA.DTVAL >= TRUNC(SYSDATE) + :P_SHELFLIFE OR DA.TIPCONTEST <> 'L' OR DTVAL IS NULL) ";
			} else {
				sql = " SELECT " +
						" ITE.NUNOTA, " +
						" ITE.SEQUENCIA, " +
						" ITE.CODPROD, " +
						" EST.CONTROLE, " +
						" EST.ESTOQUE, " +
						" FLOOR((EST.ESTOQUE) / EST.AD_QTDMINVENDA) * EST.AD_QTDMINVENDA AS ESTOQUEMULTIPLO, " +
						" ITE.QTDNEG, " +
						" EST.DTVAL, " +
						" 0 AS CODPARC, " +
						" EST.AD_QTDMINVENDA " +
						" FROM AD_VW_ESTPROPRIO EST " +
						" JOIN TGFITE ITE ON ITE.CODPROD = EST.CODPROD AND EST.CODLOCAL = ITE.CODLOCALORIG AND EST.CODEMP = ITE.CODEMP " +
						" WHERE ITE.NUNOTA = :P_NUNOTA AND ITE.SEQUENCIA = :P_SEQUENCIA " +
						" AND (EST.DTVAL >= TRUNC(SYSDATE) + :P_SHELFLIFE OR EST.TIPCONTEST <> 'L' OR EST.DTVAL IS NULL) "+
						" AND ESTOQUE > 0";
				        
			}

			sql = "S".equals(validaQtdMinima) ? sql + " AND  da.estoquemultiplo > 0" : sql;
			sql = qualNBloqVO == null ? sql + " AND da.AD_ATIVOLOTE IN ('S')" : sql + " and da.AD_ATIVOLOTE IN ('S', 'N')";

			NativeSql q = new NativeSql(jdbc);
			q.setNamedParameter("P_NUNOTA", nunota);
			q.setNamedParameter("P_SHELFLIFE", shelfLife);
            q.setNamedParameter("P_SEQUENCIA", itVO.asBigDecimal("SEQUENCIA"));

			if(!BigDecimal.valueOf(2).equals(localSeparacao)) {
				sql = sql + " ORDER BY EST.DTVAL, EST.CODPROD ";
			}

			ResultSet r = q.executeQuery(sql);

			BigDecimal qtdFaltante = BigDecimal.ZERO;
			BigDecimal quantidade = BigDecimal.ZERO;
			BigDecimal codprodold = BigDecimal.ZERO;
			BigDecimal sequenciaold = BigDecimal.ZERO;
			DynamicVO iteVO = null;

			while (r.next()) {

				BigDecimal linha = r.getBigDecimal("LINHA");
				String controle = r.getString("CONTROLE");
				BigDecimal qtdMultiplo = r.getBigDecimal("ESTOQUEMULTIPLO");
				BigDecimal qtdEstoque = r.getBigDecimal("ESTOQUE");
				BigDecimal qtdNeg = r.getBigDecimal("QTDNEG");
				BigDecimal codparcest = r.getBigDecimal("CODPARC");
				BigDecimal sequencia = r.getBigDecimal("SEQUENCIA");
				BigDecimal codprod = r.getBigDecimal("CODPROD");
				iteVO = iteDAO.findByPK(nunota, sequencia);
				BigDecimal estoque = "S".equals(validaQtdMinima) ? qtdMultiplo : qtdEstoque;
				boolean alterou = false;
				
				if (!codprod.equals(codprodold)) {

					if (qtdFaltante.compareTo(BigDecimal.ZERO) > 0) {
						DynamicVO iteVOOld = iteDAO.findByPK(nunota, sequenciaold);
						CorteHelper.insereItem(iteVOOld, qtdFaltante, " ", BigDecimal.ZERO);
					}
					qtdFaltante = qtdNeg;
				}
				codprodold = codprod;
				sequenciaold = sequencia;
				if (estoque.compareTo(BigDecimal.ZERO) > 0) {
					if (estoque.compareTo(qtdFaltante) <= 0) {
						quantidade = estoque;
						qtdFaltante = qtdFaltante.subtract(estoque);
						if (quantidade.compareTo(BigDecimal.ZERO) > 0) {
							if (linha.equals(BigDecimal.ONE) && !alterou) {
								CorteHelper.alteraItem(iteVO, quantidade, controle, codparcest);
								alterou = true;
							} else {
								CorteHelper.insereItem(iteVO, quantidade, controle, codparcest);
							}
						}
					} else {

						quantidade = qtdFaltante;
						qtdFaltante = BigDecimal.ZERO;
						if (quantidade.compareTo(BigDecimal.ZERO) > 0) {
							if (linha.equals(BigDecimal.ONE) && !alterou ) {
								CorteHelper.alteraItem(iteVO, quantidade, controle, codparcest);
								alterou = true;
							} else {
								CorteHelper.insereItem(iteVO, quantidade, controle, codparcest);
							}
						}

					}
				}
			}

			CorteHelper.limpaVazios(nunota);
			CorteHelper.recalculaNota(nunota);*/



        } catch (Exception e) {
            e.printStackTrace();
            throw new RuntimeException("Erro no evento Indica Lotes Ite: " + e.getMessage());
        } finally {
            jdbc.closeSession();
        }

    }

}
