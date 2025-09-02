package br.com.sankhya.truss.corte.helper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.UnsupportedEncodingException;
import java.math.BigDecimal;
import java.security.Principal;
import java.sql.ResultSet;
import java.sql.Timestamp;
import java.util.Collection;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Map;

import javax.servlet.RequestDispatcher;
import javax.servlet.ServletInputStream;
import javax.servlet.http.Cookie;
import javax.servlet.http.HttpServletRequest;
import javax.servlet.http.HttpSession;

import org.jdom.Content;
import org.jdom.Element;

import com.sankhya.util.XMLUtils;

import br.com.sankhya.dwf.services.ServiceUtils;
import br.com.sankhya.jape.EntityFacade;
import br.com.sankhya.jape.bmp.PersistentLocalEntity;
import br.com.sankhya.jape.dao.JdbcWrapper;
import br.com.sankhya.jape.sql.NativeSql;
import br.com.sankhya.jape.vo.DynamicVO;
import br.com.sankhya.jape.vo.EntityVO;
import br.com.sankhya.jape.wrapper.JapeFactory;
import br.com.sankhya.jape.wrapper.JapeWrapper;
import br.com.sankhya.mgecomercial.model.centrais.cac.CACSP;
import br.com.sankhya.mgecomercial.model.centrais.cac.CACSPHome;
import br.com.sankhya.modelcore.auth.AuthenticationInfo;
import br.com.sankhya.modelcore.comercial.impostos.ImpostosHelpper;
import br.com.sankhya.modelcore.util.DynamicEntityNames;
import br.com.sankhya.modelcore.util.EntityFacadeFactory;
import br.com.sankhya.ws.ServiceContext;

public class CorteHelper {
	public String validaTopCorte(BigDecimal codtipoper) throws Exception {
		EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();
		try {
			String corte = null;
			NativeSql query = new NativeSql(jdbc);
			query.setNamedParameter("P_CODTIPOPER", codtipoper);
			ResultSet r = query.executeQuery(
					"SELECT NVL(AD_CORTE,'N') AS CORTE FROM TGFTOP TPO WHERE TPO.CODTIPOPER = :P_CODTIPOPER AND TPO.DHALTER = (SELECT MAX(T.DHALTER) FROM TGFTOP T WHERE T.CODTIPOPER = TPO.CODTIPOPER)");
			while (r.next())
				corte = r.getString("CORTE");
			return corte;
		} catch (Exception e) {
			e.printStackTrace();
			throw new Exception("Falha ao validar TOP de Corte.\n" + e.getMessage());
		}
	}

	public static String parcExigeLote(BigDecimal codparc) throws Exception {
		EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();
		try {
			String exigeLote = null;
			NativeSql query = new NativeSql(jdbc);
			query.setNamedParameter("P_CODPARC", codparc);
			ResultSet r = query.executeQuery("SELECT NVL(AD_EXIGELOTE,'N') AS EXIGELOTE " +
					" FROM TGFPAR PAR " +
					" JOIN TSICID CID ON CID.CODCID = PAR.CODCID " +
					" JOIN TSIUFS UFS ON UFS.CODUF = CID.UF " +
					" JOIN TSIPAI PAI ON PAI.CODPAIS = UFS.CODPAIS " +
					" WHERE PAR.CODPARC = :P_CODPARC ");
			while (r.next())
				exigeLote = r.getString("EXIGELOTE");
			return exigeLote;
		} catch (Exception e) {
			e.printStackTrace();
			throw new Exception("Falha ao validar Exigência de Lote.\n" + e.getMessage());
		}
	}

	public static String validaTopIndicaLote(BigDecimal codtipoper) throws Exception {
		EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();
		try {
			jdbc.openSession();
			String indicaLote = null;
			NativeSql query = new NativeSql(jdbc);
			query.setNamedParameter("P_CODTIPOPER", codtipoper);
			ResultSet r = query.executeQuery(
					"SELECT NVL(AD_INDICALOTE,'N') AS INDICALOTE FROM TGFTOP TPO WHERE TPO.CODTIPOPER = :P_CODTIPOPER AND TPO.DHALTER = (SELECT MAX(T.DHALTER) FROM TGFTOP T WHERE T.CODTIPOPER = TPO.CODTIPOPER)");
			while (r.next())
				indicaLote = r.getString("INDICALOTE");
			return indicaLote;
		} catch (Exception e) {
			e.printStackTrace();
			throw new Exception("Falha ao validar TOP de Corte.\n" + e.getMessage());
		} finally {
			jdbc.closeSession();
		}
	}

	public static BigDecimal buscaTopCorte(DynamicVO cabVO, JdbcWrapper jdbc) throws Exception {
		try {
			BigDecimal codtipoper = cabVO.asBigDecimal("CODTIPOPER");
			Timestamp dhtipoper = null;
			NativeSql q = new NativeSql(jdbc);
			q.setNamedParameter("P_CODTIPOPER", cabVO.asBigDecimal("CODTIPOPER"));
			ResultSet r = q.executeQuery("SELECT MAX(DHALTER) AS DHALTER FROM TGFTOP WHERE CODTIPOPER = :P_CODTIPOPER");
			while (r.next())
				dhtipoper = r.getTimestamp("DHALTER");
			JapeWrapper topDAO = JapeFactory.dao("TipoOperacao");
			DynamicVO topVO = topDAO.findByPK(new Object[] { codtipoper, dhtipoper });
			BigDecimal topCorte = topVO.asBigDecimal("AD_TOPCORTEGLOBAL");
			if (topCorte == null || BigDecimal.ZERO.equals(topCorte))
				throw new Exception("Nexiste TOP de corte cadastrada para a TOP " + cabVO.asBigDecimal("CODTIPOPER"));
			return topCorte;
		} catch (Exception e) {
			e.printStackTrace();
			throw new Exception("Falha ao buscar TOP de faturamento.\n" + e.getMessage());
		}
	}

	public static void gravaStatusPed(BigDecimal nunota, String statusped) throws Exception {
		JapeWrapper cabDAO = JapeFactory.dao(DynamicEntityNames.CABECALHO_NOTA);

		cabDAO.prepareToUpdateByPK(nunota)
				.set("AD_STATUSPED", statusped)
				.update();
	}


	public static void indicaLotes(BigDecimal nunota, BigDecimal seqItem) throws Exception {
		JapeWrapper iteDAO = JapeFactory.dao("ItemNota");
		JapeWrapper cabDAO = JapeFactory.dao("CabecalhoNota");
		JapeWrapper parDAO = JapeFactory.dao(DynamicEntityNames.PARCEIRO);
		JapeWrapper topDAO = JapeFactory.dao(DynamicEntityNames.TIPO_OPERACAO);
		JapeWrapper qualNBloqDAO = JapeFactory.dao("AD_QUALIDADENBLOQUEIA");
		EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		JdbcWrapper jdbc = dwfEntityFacade.getJdbcWrapper();

		try {
			DynamicVO cabVO = cabDAO.findByPK(nunota);
			DynamicVO parVO = parDAO.findByPK(cabVO.asBigDecimal("CODPARC"));
			DynamicVO topVO = topDAO.findByPK(cabVO.asBigDecimal("CODTIPOPER"), cabVO.asTimestamp("DHTIPOPER"));
			BigDecimal shelfLife = parVO.asBigDecimal("AD_SHELFLIFE");
			String validaQtdMinima = "S".equals(topVO.asString("AD_VALIDAQTDMIN")) ? "S" : "N";
			String vendaOutlet = "S".equals(topVO.asString("AD_VENDAOUTLET")) ? "S" : "N";
			BigDecimal localSeparacao = topVO.asBigDecimal("AD_LOCALSEPARACAO");
			DynamicVO qualNBloqVO = qualNBloqDAO.findOne("CODTIPOPER = ?", cabVO.asBigDecimal("CODTIPOPER"));

			if ("N".equals(vendaOutlet) && shelfLife == null) {
				throw new RuntimeException("<b>Parceiro não tem shelflife cadastrado!! Procure a área responsável.</b>");
			}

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
						+ "	    NUNOTA = :P_NUNOTA "
						+ "	    AND CODPARC > 0 "
						+ "	    AND ESTOQUE > 0 "
						+ "	    AND t.qtd_acumulada > 0 "
						+ "	) "
						+ "	SELECT "
						+ "       ROW_NUMBER() OVER (PARTITION BY SEQUENCIA ORDER BY SEQUENCIA, QTD_ACUMULADA) AS LINHA, "
						+ "	  da.* "
						+ "	FROM "
						+ "	  DadosComLinha DA WHERE (DA.DTVAL >= TRUNC(SYSDATE) + :P_SHELFLIFE OR DA.TIPCONTEST <> 'L' OR DA.DTVAL IS NULL) ";
						sql = BigDecimal.ZERO.equals(seqItem) ? sql : sql + " AND DA.SEQUENCIA = :P_SEQUENCIA ";
						sql = "S".equals(validaQtdMinima) ? sql + " AND  DA.estoquemultiplo > 0" : sql;
			sql = qualNBloqVO == null ? sql + " AND DA.AD_ATIVOLOTE IN ('S')" : sql + " and DA.AD_ATIVOLOTE IN ('S', 'N')";
			} else {
				sql = " SELECT " +
						"       ROW_NUMBER() OVER (PARTITION BY ITE.SEQUENCIA  ORDER BY EST.DTVAL, EST.CODPROD) AS LINHA, " +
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
						" FROM AD_VW_ESTPROPRIO EST   " +
						" JOIN TGFITE ITE ON ITE.CODPROD = EST.CODPROD AND EST.CODLOCAL = ITE.CODLOCALORIG AND EST.CODEMP = ITE.CODEMP " +
						" WHERE ITE.NUNOTA = :P_NUNOTA " +
						" AND (EST.DTVAL >= TRUNC(SYSDATE) + :P_SHELFLIFE OR EST.TIPCONTEST <> 'L' OR EST.DTVAL IS NULL) "+
						" AND EST.ESTOQUE > 0";
				sql = BigDecimal.ZERO.equals(seqItem) ? sql : sql + " AND ITE.SEQUENCIA = :P_SEQUENCIA ";
				sql = "S".equals(validaQtdMinima) ? sql + " AND  FLOOR((EST.ESTOQUE) / EST.AD_QTDMINVENDA) * EST.AD_QTDMINVENDA > 0" : sql;
				sql = qualNBloqVO == null ? sql + " AND EST.AD_ATIVOLOTE IN ('S')" : sql + " and EST.AD_ATIVOLOTE IN ('S', 'N')";

			}
			



			NativeSql q = new NativeSql(jdbc);
			q.setNamedParameter("P_NUNOTA", nunota);
			q.setNamedParameter("P_SHELFLIFE", shelfLife);
			q.setNamedParameter("P_SEQUENCIA", seqItem);

			if (!BigDecimal.valueOf(2).equals(localSeparacao)) {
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
						insereItem(iteVOOld, qtdFaltante, " ", BigDecimal.ZERO);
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
								alteraItem(iteVO, quantidade, controle, codparcest);
								alterou = true;
							} else {
								insereItem(iteVO, quantidade, controle, codparcest);
							}
						}
					} else {

						quantidade = qtdFaltante;
						qtdFaltante = BigDecimal.ZERO;
						if (quantidade.compareTo(BigDecimal.ZERO) > 0) {
							if (linha.equals(BigDecimal.ONE) && !alterou) {
								alteraItem(iteVO, quantidade, controle, codparcest);
								alterou = true;
							} else {
								insereItem(iteVO, quantidade, controle, codparcest);
							}
						}
					}
				}
			}

			if(qtdFaltante.compareTo(BigDecimal.ZERO) > 0 && seqItem.compareTo(BigDecimal.ZERO) > 0){
				throw new Error("A quantidade informada está disponível em estoque, porém faltou " + qtdFaltante + " unidades para fechar a quantidade fechada de lote.");
			}

			limpaVazios(nunota);
			recalculaNota(nunota);

			cabDAO.prepareToUpdate(cabVO)
					.set("AD_DESCONSCORTE", "S")
					.update();

		} catch (Exception e) {
			e.printStackTrace();
			throw new Exception("Erro ao indicar Lotes: " + e.getMessage());
		} finally {
			jdbc.closeSession();
		}

	}
	
	public static void limpaVazios(BigDecimal nunota) throws Exception {
		JapeWrapper iteDAO = JapeFactory.dao(DynamicEntityNames.ITEM_NOTA);
		Collection<DynamicVO> itesVO = iteDAO.find("NUNOTA = ? AND CONTROLE = ' '", nunota);
		JapeWrapper proDAO = JapeFactory.dao(DynamicEntityNames.PRODUTO);

		for (DynamicVO iteVO : itesVO) {
			DynamicVO proVO = proDAO.findByPK(iteVO.asBigDecimal("CODPROD"));
			if ("L".equals(proVO.asString("TIPCONTEST"))) {
				String motcorte = iteVO.asBigDecimal("AD_CODPARCEST") == null ? "RT" : "RP";
				iteDAO.prepareToUpdateByPK(nunota, iteVO.asBigDecimal("SEQUENCIA"))
						.set("AD_CLASSCORT", motcorte)
						.update();
				iteDAO.delete(new Object[] { nunota, iteVO.asBigDecimal("SEQUENCIA") });
			}
		}

		itesVO = iteDAO.find("NUNOTA = ?", nunota);
		for (DynamicVO iteVO : itesVO) {
			iteDAO.prepareToUpdateByPK(nunota, iteVO.asBigDecimal("SEQUENCIA"))
					.set("AD_BLOQVALQTDMIN", "N")
					.update();
		}

	}

	public static void alteraItem(DynamicVO iteVO, BigDecimal quantidade, String controle, BigDecimal codparcest)
			throws Exception {
		EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		try {
			iteVO.setProperty("CONTROLE", controle);
			iteVO.setProperty("QTDNEG", quantidade);
			iteVO.setProperty("VLRTOT", quantidade.multiply(iteVO.asBigDecimal("VLRUNIT")));
			iteVO.setProperty("VLRTOTMOE", iteVO.asBigDecimal("VLRUNITMOE").multiply(quantidade));
			iteVO.setProperty("AD_CLASSCORT", "L");
			iteVO.setProperty("AD_CODPARCEST", codparcest);
			iteVO.setProperty("AD_BLOQVALQTDMIN", "S");
			dwfEntityFacade.saveEntity(DynamicEntityNames.ITEM_NOTA, (EntityVO) iteVO);
			iteVO.setProperty("AD_CLASSCORT", null);
			dwfEntityFacade.saveEntity(DynamicEntityNames.ITEM_NOTA, (EntityVO) iteVO);
		} catch (Exception e) {
			throw new Exception("Erro ao alterar itens de lote: " + e.getMessage());
		}
	}

	public static BigDecimal insereItem(DynamicVO iteVO, BigDecimal quantidade, String controle, BigDecimal codparcEst)
			throws Exception {
		JapeWrapper iteDAO = JapeFactory.dao("ItemNota");

		try {
			DynamicVO itVO = iteDAO
					.create()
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
					.set("VLRUNITMOE", iteVO.asBigDecimal("VLRUNITMOE"))
					.set("VLRTOTMOE", iteVO.asBigDecimal("VLRUNITMOE").multiply(quantidade))
					.save();
			return itVO.asBigDecimal("SEQUENCIA");
		} catch (Exception e) {
			throw new Exception("Erro ao incluir itens de lote: " + e.getMessage());
		}
	}


	public static void recalculaNota(BigDecimal nunota) throws Exception {
		JapeWrapper cabDAO = JapeFactory.dao("CabecalhoNota");
		DynamicVO cabVO = cabDAO.findByPK(new Object[] { nunota });
		EntityFacade dwfEntityFacade = EntityFacadeFactory.getDWFFacade();
		PersistentLocalEntity persistentEntityCab = dwfEntityFacade.findEntityByPrimaryKey("CabecalhoNota",
				new Object[] { nunota });
		ImpostosHelpper imposto = new ImpostosHelpper();
		imposto.carregarNota(nunota);
		imposto.calculaICMS(true);
		imposto.totalizarNota(nunota);
		imposto.setForcarRecalculo(true);
		imposto.setAtualizaImpostos(true);
		imposto.setCalcularTudo(true);
		imposto.calcularImpostos(nunota);
		imposto.salvarNota();
		BigDecimal totalNota = imposto.calcularTotalNota(cabVO.asBigDecimal("NUNOTA"),
				imposto.calcularTotalItens(cabVO.asBigDecimal("NUNOTA"), false));
		cabVO.setProperty("VLRNOTA", totalNota);
		persistentEntityCab.setValueObject((EntityVO) cabVO);
	}

	public void alterarItem(DynamicVO iteVO, BigDecimal qtdneg) throws Exception {
		try {
			CACSP cacSP = (CACSP) ServiceUtils.getStatelessFacade("mge/com/ejb/session/CACSP", CACSPHome.class);
			ServiceContext ctx = new ServiceContext(null);
			ctx.setAutentication(AuthenticationInfo.getCurrent());
			ctx.makeCurrent();
			Element requestBody = ctx.getRequestBody();
			Element responseBody = ctx.getBodyElement();
			responseBody.removeContent();
			requestBody.removeContent();
			Element notaElem = new Element("nota");
			XMLUtils.addAttributeElement(notaElem, "NUNOTA", iteVO.asBigDecimal("NUNOTA"));
			Element itensElem = new Element("itens");
			Element itemElem = new Element("item");
			XMLUtils.addContentElement(itemElem, "NUNOTA", iteVO.asBigDecimal("NUNOTA"));
			XMLUtils.addContentElement(itemElem, "SEQUENCIA", iteVO.asBigDecimal("SEQUENCIA"));
			XMLUtils.addContentElement(itemElem, "CODPROD", iteVO.asBigDecimal("CODPROD"));
			XMLUtils.addContentElement(itemElem, "QTDNEG", qtdneg);
			XMLUtils.addContentElement(itemElem, "CONTROLE", iteVO.asString("CONTROLE"));
			XMLUtils.addContentElement(itemElem, "VLRUNIT", iteVO.asBigDecimal("VLRUNIT"));
			XMLUtils.addContentElement(itemElem, "VLRTOT", iteVO.asBigDecimal("VLRUNIT").multiply(qtdneg));
			XMLUtils.addContentElement(itemElem, "CODLOCALORIG", iteVO.asBigDecimal("CODLOCALORIG"));
			XMLUtils.addContentElement(itemElem, "CODVOL", iteVO.asString("CODVOL"));
			XMLUtils.addContentElement(itemElem, "PERCDESC", iteVO.asBigDecimal("PERCDESC"));
			XMLUtils.addContentElement(itemElem, "CALCULARDESCONTO", "S");
			XMLUtils.addContentElement(itemElem, "IGNORARRECALCDESC", "N");
			itensElem.addContent((Content) itemElem);
			notaElem.addContent((Content) itensElem);
			requestBody.addContent(notaElem.detach());
			cacSP.incluirAlterarItemNota(ctx);
		} catch (Exception e) {
			e.printStackTrace();
			throw new Exception("Erro ao editar item do pedido.\n" + e.getMessage());
		}
	}

	public static ServiceContext createServiceContext() {
		ServiceContext ctx = new ServiceContext(new HttpServletRequest() {
			public void setCharacterEncoding(String arg0) throws UnsupportedEncodingException {
			}

			public void setAttribute(String arg0, Object arg1) {
			}

			public void removeAttribute(String arg0) {
			}

			public boolean isSecure() {
				return false;
			}

			public int getServerPort() {
				return 0;
			}

			public String getServerName() {
				return null;
			}

			public String getScheme() {
				return null;
			}

			public RequestDispatcher getRequestDispatcher(String arg0) {
				return null;
			}

			public String getRemoteHost() {
				return null;
			}

			public String getRemoteAddr() {
				return null;
			}

			public String getRealPath(String arg0) {
				return null;
			}

			public BufferedReader getReader() throws IOException {
				return null;
			}

			public String getProtocol() {
				return null;
			}

			public String[] getParameterValues(String arg0) {
				return null;
			}

			public Enumeration getParameterNames() {
				return null;
			}

			public Map getParameterMap() {
				return null;
			}

			public String getParameter(String arg0) {
				return "<root><requestBody></requestBody></root>";
			}

			public Enumeration getLocales() {
				return null;
			}

			public Locale getLocale() {
				return null;
			}

			public ServletInputStream getInputStream() throws IOException {
				return null;
			}

			public String getContentType() {
				return null;
			}

			public int getContentLength() {
				return 0;
			}

			public String getCharacterEncoding() {
				return null;
			}

			public Enumeration getAttributeNames() {
				return null;
			}

			public Object getAttribute(String arg0) {
				return null;
			}

			public boolean isUserInRole(String arg0) {
				return false;
			}

			public boolean isRequestedSessionIdValid() {
				return false;
			}

			public boolean isRequestedSessionIdFromUrl() {
				return false;
			}

			public boolean isRequestedSessionIdFromURL() {
				return false;
			}

			public boolean isRequestedSessionIdFromCookie() {
				return false;
			}

			public Principal getUserPrincipal() {
				return null;
			}

			public HttpSession getSession(boolean arg0) {
				return null;
			}

			public HttpSession getSession() {
				return null;
			}

			public String getServletPath() {
				return null;
			}

			public String getRequestedSessionId() {
				return null;
			}

			public StringBuffer getRequestURL() {
				return null;
			}

			public String getRequestURI() {
				return null;
			}

			public String getRemoteUser() {
				return null;
			}

			public String getQueryString() {
				return null;
			}

			public String getPathTranslated() {
				return null;
			}

			public String getPathInfo() {
				return null;
			}

			public String getMethod() {
				return null;
			}

			public int getIntHeader(String arg0) {
				return 0;
			}

			public Enumeration getHeaders(String arg0) {
				return null;
			}

			public Enumeration getHeaderNames() {
				return null;
			}

			public String getHeader(String arg0) {
				return null;
			}

			public long getDateHeader(String arg0) {
				return 0L;
			}

			public Cookie[] getCookies() {
				return null;
			}

			public String getContextPath() {
				return null;
			}

			public String getAuthType() {
				return null;
			}
		});
		ctx.makeCurrent();
		ctx.setAutentication(AuthenticationInfo.getCurrent());
		return ctx;
	}
}
