package ca.pgon.linkvalidator;

import java.util.List;

import com.foilen.smalltools.tools.ResourceTools;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

/**
 * Tests for {@link LinksRetriever}.
 */
public class LinksRetrieverTest {

    private LinksRetriever linksRetrieverSample1;

    @BeforeEach
    public void before() {
        linksRetrieverSample1 = new LinksRetriever(ResourceTools.getResourceAsString("LinksRetriever-sample1.html", LinksRetrieverTest.class), "http://www.pgon.ca/category/blog/index.html");
    }

    @Test
    public void testGetAs() {
        List<String> links = linksRetrieverSample1.getAs();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(4, links.size());
        int i = 0;
        Assertions.assertEquals("http://google.com", links.get(i++));
        Assertions.assertEquals("http://www.pgon.ca/category/blog/images/test.png", links.get(i++));
        Assertions.assertEquals("http://www.pgon.ca/images/test.png", links.get(i++));
        Assertions.assertEquals("http://www.pgon.ca/category/images/test.png", links.get(i++));
    }

    @Test
    public void testGetEmbeds() {
        List<String> links = linksRetrieverSample1.getEmbeds();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(1, links.size());
        int i = 0;
        Assertions.assertEquals("http://www.pgon.ca/category/blog/files/embedJarisFLVPlayer.swf", links.get(i++));
    }

    @Test
    public void testGetIframes() {
        List<String> links = linksRetrieverSample1.getIframes();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(1, links.size());
        int i = 0;
        Assertions.assertEquals("http://www.youtube.com/embed/aaa", links.get(i++));
    }

    @Test
    public void testGetImages() {
        List<String> links = linksRetrieverSample1.getImages();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(1, links.size());
        int i = 0;
        Assertions.assertEquals("http://www.pgon.ca/category/blog/Tor-Etre-un-noeud-de-sortie.png", links.get(i++));
    }

    @Test
    public void testGetLinks() {
        List<String> links = linksRetrieverSample1.getLinks();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(12, links.size());
        int i = 0;
        Assertions.assertEquals("http://www.pgon.ca/images/favicon.png", links.get(i++));
        Assertions.assertEquals("http://www.pgon.ca/images/favicon.png", links.get(i++));
        Assertions.assertEquals("http://www.pgon.ca/css/bootstrap.min.css", links.get(i++));
        Assertions.assertEquals("http://www.pgon.ca/external/video-js/video-js.min.css", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/xmlrpc.php", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/category/fr/feed", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/xmlrpc.php?rsd", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/wp-includes/wlwmanifest.xml", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/fr/mailinglist", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/fr/vous-tenir-a-jour-sur-les-nouveautes", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/?p=1294", links.get(i++));
    }

    @Test
    public void testGetObjects() {
        List<String> links = linksRetrieverSample1.getObjects();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(1, links.size());
        int i = 0;
        Assertions.assertEquals("http://www.pgon.ca/category/blog/files/JarisFLVPlayer.swf", links.get(i++));
    }

    @Test
    public void testGetScripts() {
        List<String> links = linksRetrieverSample1.getScripts();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(3, links.size());
        int i = 0;
        Assertions.assertEquals("http://www.pgon.ca/external/video-js/video.js", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/wp-includes/js/jquery/jquery.js?ver=1.10.2", links.get(i++));
        Assertions.assertEquals("http://www.pgon.com/wp-includes/js/jquery/jquery-migrate.min.js?ver=1.2.1", links.get(i++));
    }

    @Test
    public void testGetSources() {
        List<String> links = linksRetrieverSample1.getSources();
        Assertions.assertNotNull(links);
        Assertions.assertEquals(1, links.size());
        int i = 0;
        Assertions.assertEquals("https://s3.amazonaws.com/foilen/Tor%20-%20Etre%20un%20noeud%20de%20sortie.mp4", links.get(i++));
    }
}
