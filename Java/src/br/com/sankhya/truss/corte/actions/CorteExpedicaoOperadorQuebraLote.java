package br.com.sankhya.truss.corte.actions;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import com.sankhya.util.TimeUtils;

import br.com.sankhya.jape.EntityFacade;
import br.com.sankhya.jape.bmp.PersistentLocalEntity;
import br.com.sankhya.jape.dao.JdbcWrapper;
import br.com.sankhya.jape.sql.NativeSql;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.vo.EntityVO;
import br.com.sankhya.jape.wrapper.JapeFactory;
import br.com.sankhya.jape.wrapper.JapeWrapper;
import br.com.sankhya.modelcore.auth.AuthenticationInfo;
import br.com.sankhya.modelcore.comercial.CentralItemNota;
import br.com.sankhya.modelcore.comercial.centrais.CACHelper;
import br.com.sankhya.modelcore.comercial.impostos.ImpostosHelpper;
import br.com.sankhya.modelcore.util.DynamicEntityNames;
import br.com.sankhya.modelcore.util.EntityFacadeFactory;
import br.com.sankhya.truss.corte.helper.CorteHelper;
import br.com.sankhya.ws.ServiceContext;

public class CorteExpedicaoOperadorQuebraLote {
    private static BigDecimal shelflife = null;
    public void executaCorte(BigDecimal nunota) throws Exception {
        try {
            JapeWrapper iteDAO = JapeFactory.dao(DynamicEntityNames.ITEM_NOTA);
            JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);
            JapeWrapper proDAO = JapeFactory.dao(DynamicEntityNames.PRODUTO);
            JapeWrapper parDAO = JapeFactory.dao(DynamicEntityNames.PARCEIRO);
            JapeWrapper prefDAO = JapeFactory.dao(DynamicEntityNames.PARAMETRO_SISTEMA);
            EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
            JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();

            ServiceContext sctx = new ServiceContext(null);
            sctx.setAutentication(AuthenticationInfo.getCurrent());
            sctx.makeCurrent();

            DynamicVO cabVO = cabDAO.findByPK(nunota);
            DynamicVO parVO = parDAO.findByPK(cabVO.asBigDecimal("CODPARC"));

            

            if (!cabVO.asString("AD_STATUSPED").equals("4")) {
                throw new Exception("O Pedido deve estar com status Pedido Aprovado.");
            }

            Collection<DynamicVO> itesVO = iteDAO.find("NUNOTA = ?", nunota);
            int qtdItens = itesVO.size();
            int countDel = 0;

            BigDecimal adcShelfLife = prefDAO.findOne("CHAVE = ?", "DIAADCSHELFLIFE").asBigDecimalOrZero("INTEIRO");
            BigDecimal shelflife = parVO.asBigDecimal("AD_SHELFLIFE");

            if(shelflife == null){
                throw new Exception("<b>Parceiro não tem Shelf Life cadastrado. Procure a área responsável</b>");
            } else {
                shelflife = shelflife.add(adcShelfLife);
            }

            this.shelflife = shelflife;

            NativeSql s = new NativeSql(jdbc);
      s.setNamedParameter("P_NUNOTA", nunota);
      ResultSet result = s.executeQuery(" SELECT ITE.CODPROD, NVL(LEAST(FLOOR(SUM(EST.ESTOQUE) / PRO.AD_QTDMINVENDA) * PRO.AD_QTDMINVENDA,ITE.QTDNEG),0) AS QTDPEDIDO, ITE.SEQUENCIA, ITE.QTDNEG, PRO.AD_QTDMINVENDA  FROM AD_VW_ESTOQUEPORPARCEIRO EST  RIGHT JOIN TGFPRO PRO ON PRO.CODPROD = EST.CODPROD  RIGHT JOIN TGFITE ITE ON ITE.CODPROD = EST.CODPROD AND ITE.CODEMP = EST.CODEMP AND ITE.CODLOCALORIG = EST.CODLOCAL  WHERE ITE.NUNOTA = :P_NUNOTA  AND EST.AD_ATIVOLOTE = 'S' GROUP BY ITE.CODPROD, PRO.AD_QTDMINVENDA, ITE.SEQUENCIA, ITE.QTDNEG ");


            while (result.next()) {

                BigDecimal sequencia = result.getBigDecimal("SEQUENCIA");
                BigDecimal qtdpedido = result.getBigDecimal("QTDPEDIDO");
                BigDecimal qtdneg = result.getBigDecimal("QTDNEG");
                BigDecimal qtdMinVenda = result.getBigDecimal("AD_QTDMINVENDA");
                DynamicVO iteVO = iteDAO.findByPK(nunota, sequencia);
                
                

                if(qtdpedido.compareTo(BigDecimal.ZERO) <= 0) {
                    countDel++;
                    iteDAO.prepareToUpdateByPK(nunota, sequencia)
                            .set("AD_CLASSCORT", "RT")
                            .update();
                    iteDAO.delete(new Object[]{nunota, sequencia});

                } else if (qtdpedido.compareTo(qtdneg) < 0){
                    iteDAO.prepareToUpdateByPK(nunota, sequencia)
                            .set("AD_CLASSCORT", "RP")
                            .update();

                    iteVO.setProperty("QTDNEG", qtdpedido);
                    iteVO.setProperty("AD_BLOQVALQTDMIN", "S");
                    iteVO.setProperty("VLRTOT", qtdpedido.multiply(iteVO.asBigDecimal("VLRUNIT")));

                    CentralItemNota itemNota = new CentralItemNota();
                    itemNota.recalcularValores("QTDNEG", qtdpedido.toString(), iteVO, nunota);


                    List<DynamicVO> itensVO = new ArrayList<DynamicVO>();
                    itensVO.add(iteVO);

                    CACHelper cacHelper = new CACHelper();
                    cacHelper.incluirAlterarItem(nunota, sctx, null, true, itensVO);

                    iteVO.setProperty("AD_CLASSCORT", null);
                    dwfEntityFacade.saveEntity(DynamicEntityNames.ITEM_NOTA, (EntityVO) iteVO);

                }

            }

            
            // Atualiza a TOP de Corte
            BigDecimal topCorte = CorteHelper.buscaTopCorte(cabVO, jdbc);
            Timestamp dhTopCorte = null;
            NativeSql sql = new NativeSql(jdbc);
            sql.setNamedParameter("P_CODTIPOPER", topCorte);
            ResultSet rs = sql.executeQuery("SELECT MAX(DHALTER) AS DHALTER FROM TGFTOP WHERE CODTIPOPER = :P_CODTIPOPER");
            if (rs.next()) {
                dhTopCorte = rs.getTimestamp("DHALTER");
            }

            cabDAO.prepareToUpdate(cabVO)
                    .set("CODTIPOPER", topCorte)
                    .set("DHTIPOPER", dhTopCorte)
                    .update();


            // Atualiza itens para reservar
            NativeSql q = new NativeSql(jdbc);
            q.setNamedParameter("P_NUNOTA", nunota);
            ResultSet r = q.executeQuery("SELECT NUNOTA, SEQUENCIA FROM TGFITE WHERE NUNOTA = :P_NUNOTA");

            while (r.next()) {
                iteDAO.prepareToUpdateByPK(r.getBigDecimal("NUNOTA"), r.getBigDecimal("SEQUENCIA"))
                        .set("ATUALESTOQUE", BigDecimal.ONE)
                        .set("RESERVA", "S")
                        .update();
            }


            if (countDel == qtdItens) {
                cabDAO.prepareToUpdateByPK(nunota)
                        .set("AD_CLASSCORTE", "RT")
                        .update();

                cabDAO.deleteByCriteria("NUNOTA = ?", nunota);
            } else {

                indicaLotes(nunota);
                cabDAO.prepareToUpdate(cabVO)
                        .set("AD_DTLIBEXP", TimeUtils.getNow())
                        .set("AD_STATUSPED", "28")
                        .update();

            }

        } catch (Exception e) {
            e.printStackTrace();
            throw new Exception(e.getMessage());
        }
    }

    private void limpaVazios(BigDecimal nunota) throws Exception {
        JapeWrapper iteDAO = JapeFactory.dao(DynamicEntityNames.ITEM_NOTA);
        Collection<DynamicVO> itesVO = iteDAO.find("NUNOTA = ? AND CONTROLE = ' '", nunota);
        JapeWrapper proDAO = JapeFactory.dao(DynamicEntityNames.PRODUTO);

        for(DynamicVO iteVO : itesVO) {
            DynamicVO proVO = proDAO.findByPK(iteVO.asBigDecimal("CODPROD"));
            if("L".equals(proVO.asString("TIPCONTEST"))){
                String motcorte = iteVO.asBigDecimal("AD_CODPARCEST") == null ? "RT" : "RP";
                iteDAO.prepareToUpdateByPK(nunota, iteVO.asBigDecimal("SEQUENCIA"))
                        .set("AD_CLASSCORT", motcorte)
                        .update();
                iteDAO.delete(new Object[]{nunota, iteVO.asBigDecimal("SEQUENCIA")});
            }
        }

        itesVO = iteDAO.find("NUNOTA = ?", nunota);
        for(DynamicVO iteVO : itesVO) {
            iteDAO.prepareToUpdateByPK(nunota, iteVO.asBigDecimal("SEQUENCIA"))
                    .set("AD_BLOQVALQTDMIN", "N")
                    .update();
        }

    }

    private void indicaLotes(BigDecimal nunota) throws Exception {
        JapeWrapper iteDAO = JapeFactory.dao(DynamicEntityNames.ITEM_NOTA);
        JapeWrapper proDAO = JapeFactory.dao(DynamicEntityNames.PRODUTO);
        JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);
        Collection<DynamicVO> itesVO = iteDAO.find("NUNOTA = ?", nunota);
        EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();
        DynamicVO cabVO = cabDAO.findByPK(nunota);
        try {
            NativeSql q = new NativeSql(jdbc);
            q.setNamedParameter("P_NUNOTA", nunota);
            ResultSet r = q.executeQuery("WITH DadosComLinha AS ( "
            		  +" SELECT "
            		    +"t.* "
            		  +"FROM "
            		    +"AD_VW_QUEBRALOTE t "
            	+"  WHERE "
            	+"	    NUNOTA = :P_NUNOTA AND T.AD_ATIVOLOTE = 'S' "
            	+"	    AND CODPARC > 0 "
            	+"	    AND ESTOQUE > 0 "
            	+"	    AND t.qtd_acumulada > 0 "
            	+"	) "
            	+"	SELECT "
                +"       ROW_NUMBER() OVER (PARTITION BY SEQUENCIA ORDER BY SEQUENCIA, QTD_ACUMULADA) AS LINHA, "
            	+"	  da.* "
            	+"	FROM "
            	+"	  DadosComLinha DA "
            	+"	WHERE "
            	+"	   da.estoquemultiplo > 0 ");
            BigDecimal qtdFaltante = BigDecimal.ZERO;
            BigDecimal quantidade = BigDecimal.ZERO;
            int count = 0;
            BigDecimal codprodold = BigDecimal.ZERO;
            BigDecimal sequenciaold = BigDecimal.ZERO;
            DynamicVO iteVO = null;
            while(r.next()) {
                BigDecimal linha = r.getBigDecimal("LINHA");
                String controle = r.getString("CONTROLE");
                BigDecimal qtdMultiplo = r.getBigDecimal("ESTOQUEMULTIPLO");
                BigDecimal qtdNeg = r.getBigDecimal("QTDNEG");
                BigDecimal codparcest = r.getBigDecimal("CODPARC");
                BigDecimal sequencia = r.getBigDecimal("SEQUENCIA");
                BigDecimal codprod = r.getBigDecimal("CODPROD");
                iteVO = iteDAO.findByPK(nunota, sequencia);
                Boolean alterou = false;
                if(!codprod.equals(codprodold)) {

                    if(qtdFaltante.compareTo(BigDecimal.ZERO) > 0) {
                        DynamicVO iteVOOld = iteDAO.findByPK(nunota, sequenciaold);
                        insereItem(iteVOOld, qtdFaltante, " ", BigDecimal.ZERO);
                    }
                    qtdFaltante = qtdNeg;
                }
                codprodold = codprod;
                sequenciaold = sequencia;
                if(qtdMultiplo.compareTo(BigDecimal.ZERO) > 0) {
                	if(qtdMultiplo.compareTo(qtdFaltante) <= 0) {
                		quantidade = qtdMultiplo;
                		qtdFaltante = qtdFaltante.subtract(qtdMultiplo);
                		if (quantidade.compareTo(BigDecimal.ZERO) > 0) {
                            if (linha.equals(BigDecimal.ONE)) {
                                alteraItem(iteVO, quantidade, controle, codparcest);
                                alterou = true;
                            } else {
                                insereItem(iteVO, quantidade, controle, codparcest);
                            }
                        }
                	} else {
                		BigDecimal seqCriado = BigDecimal.ZERO;
                		
                		quantidade = qtdFaltante;
                        qtdFaltante = BigDecimal.ZERO;
                        if(quantidade.compareTo(BigDecimal.ZERO) > 0) {
                			if (linha.equals(BigDecimal.ONE)) {
                                alteraItem(iteVO, quantidade, controle, codparcest);
                                alterou = true;
                            } else {
                            	seqCriado = insereItem(iteVO, quantidade, controle, codparcest);
                                
                            }
                			
                		}
                		
                	}
                }
            }

            if(qtdFaltante.compareTo(BigDecimal.ZERO) > 0) {
                insereItem(iteVO, qtdFaltante, " ", BigDecimal.ZERO);
            }
            cabVO.setProperty("AD_DESCONSCORTE", "N");
            dwfEntityFacade.saveEntity(DynamicEntityNames.CABECALHO_NOTA, (EntityVO) cabVO);
            limpaVazios(nunota);
            recalculaNota(nunota);
         } catch(Exception e){
            e.printStackTrace();
            throw new Exception("Erro ao indicar Lotes: " + e.getMessage());
        } finally {
            jdbc.closeSession();
        }
    }

    private static void alteraItem(DynamicVO iteVO, BigDecimal quantidade, String controle, BigDecimal codparcest) throws Exception {
        EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        try {
            iteVO.setProperty("CONTROLE", controle);
            iteVO.setProperty("QTDNEG", quantidade);
            iteVO.setProperty("VLRTOT", quantidade.multiply(iteVO.asBigDecimal("VLRUNIT")));
            iteVO.setProperty("AD_CLASSCORT", "L");
            iteVO.setProperty("AD_CODPARCEST", codparcest);
            iteVO.setProperty("AD_BLOQVALQTDMIN", "S");
            dwfEntityFacade.saveEntity(DynamicEntityNames.ITEM_NOTA, (EntityVO) iteVO);
            iteVO.setProperty("AD_CLASSCORT", null);
            dwfEntityFacade.saveEntity(DynamicEntityNames.ITEM_NOTA, (EntityVO) iteVO);
        } catch(Exception e) {
            throw new Exception("Erro ao alterar itens de lote: " + e.getMessage());
        }
    }

    private static BigDecimal insereItem(DynamicVO iteVO, BigDecimal quantidade, String controle, BigDecimal codparcEst) throws Exception {
    JapeWrapper iteDAO = JapeFactory.dao("ItemNota");
    
    try {
      DynamicVO itVO = iteDAO.create()
        .set("NUNOTA", iteVO.asBigDecimal("NUNOTA"))
        .set("CODPROD", iteVO.asBigDecimal("CODPROD"))
        .set("QTDNEG", quantidade)
        .set("CONTROLE", controle)
        .set("VLRUNIT", iteVO.asBigDecimal("VLRUNIT"))
        .set("VLRTOT", iteVO.asBigDecimal("VLRUNIT").multiply(quantidade))
        .set("CODLOCALORIG", iteVO.asBigDecimal("CODLOCALORIG"))
        .set("CODVOL", iteVO.asString("CODVOL"))
        .set("ATUALESTOQUE", iteVO.asBigDecimal("ATUALESTOQUE"))
        .set("RESERVA", iteVO.asString("RESERVA"))
        .set("NUTAB", iteVO.asBigDecimal("NUTAB"))
        .set("AD_BLOQVALQTDMIN", "S")
        .set("AD_CODPARCEST", codparcEst)
        .save();
      return itVO.asBigDecimal("SEQUENCIA");
    } catch (Exception e) {
      throw new Exception("Erro ao incluir itens de lote: " + e.getMessage());
    } 
  }


    public static void recalculaNota(BigDecimal nunota) throws Exception {
        JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);
        DynamicVO cabVO = cabDAO.findByPK(nunota);

        EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
        PersistentLocalEntity persistentEntityCab = dwfEntityFacade.findEntityByPrimaryKey(DynamicEntityNames.CABECALHO_NOTA, new Object[] { nunota});

        ImpostosHelpper imposto = new ImpostosHelpper();
        imposto.carregarNota(nunota);
        imposto.calculaICMS(true);

        imposto.totalizarNota(nunota);
        imposto.setForcarRecalculo(true);
        imposto.setAtualizaImpostos(true);
        imposto.setCalcularTudo(true);
        imposto.calcularImpostos(nunota);
        imposto.salvarNota();

        BigDecimal totalNota = imposto.calcularTotalNota(cabVO.asBigDecimal("NUNOTA"), imposto.calcularTotalItens(cabVO.asBigDecimal("NUNOTA"), false));

        cabVO.setProperty("VLRNOTA", totalNota);
        persistentEntityCab.setValueObject((EntityVO)cabVO);
    }


}


