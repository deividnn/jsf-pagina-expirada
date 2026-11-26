package com.deividnn.paginaexpirada;

import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import org.apache.catalina.Context;
import org.apache.catalina.startup.Tomcat;
import org.htmlunit.WebClient;
import org.htmlunit.html.HtmlAnchor;
import org.htmlunit.html.HtmlPage;
import org.htmlunit.html.HtmlSubmitInput;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PaginaExpiradaIT {

    private static final String CONTEXT_PATH = "/pagina-expirada";

    private static Tomcat tomcat;
    private static String baseUrl;

    @BeforeAll
    static void startServer() throws Exception {
        Path baseDir = Files.createTempDirectory("tomcat-pagina-expirada-it");
        File webappDir = new File("target/pagina-expirada").getAbsoluteFile();
        if (!webappDir.isDirectory()) {
            throw new IllegalStateException("Diretório WAR explodido não encontrado em: " + webappDir);
        }

        tomcat = new Tomcat();
        tomcat.setBaseDir(baseDir.toAbsolutePath().toString());
        tomcat.setPort(0);
        tomcat.enableNaming();
        tomcat.getConnector();

        Context context = tomcat.addWebapp(CONTEXT_PATH, webappDir.getAbsolutePath());
        context.setConfigFile(new File(webappDir, "META-INF/context.xml").toURI().toURL());

        tomcat.start();
        int port = tomcat.getConnector().getLocalPort();
        baseUrl = "http://localhost:" + port + CONTEXT_PATH;
    }

    @AfterAll
    static void stopServer() throws Exception {
        if (tomcat != null) {
            tomcat.stop();
            tomcat.destroy();
        }
    }

    @Test
    void shouldStayOnIndexWhenSessionIsActiveAndRedirectToErrorWhenSessionExpires() throws Exception {
        try (WebClient webClient = new WebClient()) {
            webClient.getOptions().setJavaScriptEnabled(true);
            webClient.getOptions().setCssEnabled(false);
            webClient.getOptions().setThrowExceptionOnScriptError(true);

            // 1. Carrega a página inicial e valida o timer de countdown + botão desabilitado inicialmente
            HtmlPage indexPage = webClient.getPage(baseUrl + "/index.jsf");
            assertEquals(200, indexPage.getWebResponse().getStatusCode());
            assertTrue(indexPage.asNormalizedText().contains("Após 1 minuto a página irá expirar"));
            assertNotNull(indexPage.getHtmlElementById("countdown"));
            assertEquals("60", indexPage.getHtmlElementById("countdown").getAttribute("data-timeout"));

            HtmlSubmitInput okButton = indexPage.getHtmlElementById("demoForm:okButton");
            assertNotNull(okButton);
            assertTrue(okButton.isDisabled(), "O botão ok deve iniciar desabilitado enquanto o cronômetro está rodando");

            // 2. Habilita o botão (simulando fim do cronômetro) com sessão ainda ativa: deve permanecer em index.jsf
            okButton.removeAttribute("disabled");
            okButton.click();
            webClient.waitForBackgroundJavaScript(1_500);
            HtmlPage pageAfterActiveAjax = (HtmlPage) webClient.getCurrentWindow().getEnclosedPage();
            assertTrue(
                    pageAfterActiveAjax.getUrl().getPath().endsWith("/index.jsf"),
                    "Com sessão ativa, a página deve continuar em index.jsf, mas foi para: " + pageAfterActiveAjax.getUrl()
            );

            // 3. Simula expiração de sessão limpando cookies (JSESSIONID), habilita o botão e clica novamente
            webClient.getCookieManager().clearCookies();
            HtmlSubmitInput okButtonAfterRefresh = pageAfterActiveAjax.getHtmlElementById("demoForm:okButton");
            okButtonAfterRefresh.removeAttribute("disabled");
            okButtonAfterRefresh.click();
            webClient.waitForBackgroundJavaScript(1_500);

            HtmlPage errorPage = (HtmlPage) webClient.getCurrentWindow().getEnclosedPage();
            assertTrue(
                    errorPage.getUrl().getPath().endsWith("/error.jsf"),
                    "Após expiração da sessão, deve redirecionar para error.jsf, mas foi para: " + errorPage.getUrl()
            );
            assertTrue(errorPage.asNormalizedText().contains("Página expirada"));

            // 4. Clica no link de retorno para index e valida que o context path /pagina-expirada foi preservado
            HtmlAnchor indexLink = errorPage.getHtmlElementById("indexLink");
            HtmlPage returnedIndex = indexLink.click();
            assertEquals(200, returnedIndex.getWebResponse().getStatusCode());
            assertTrue(
                    returnedIndex.getUrl().getPath().endsWith(CONTEXT_PATH + "/index.jsf"),
                    "Link de retorno deve apontar para " + CONTEXT_PATH + "/index.jsf, mas apontou para: " + returnedIndex.getUrl()
            );
        }
    }
}
