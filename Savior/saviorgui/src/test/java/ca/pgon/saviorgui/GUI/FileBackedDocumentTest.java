package ca.pgon.saviorgui.GUI;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Random;

import javax.swing.text.BadLocationException;
import javax.swing.text.Element;
import javax.swing.text.Segment;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

public class FileBackedDocumentTest {

    private Path tempFile;
    private FileBackedDocument doc;

    @BeforeEach
    public void setUp() throws IOException {
        tempFile = Files.createTempFile("file-backed-document-test-", ".log");
        doc = new FileBackedDocument(tempFile);
    }

    @AfterEach
    public void tearDown() throws IOException {
        doc.close();
        Files.deleteIfExists(tempFile);
    }

    @Test
    public void appendAndReadBackEverything() throws Exception {
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < 5000; i++) {
            String line = "2026-01-01 12:00:00 Adding /some/path/fichier numéro " + i + " — café ☕ 中文\n";
            doc.insertString(doc.getLength(), line, null);
            expected.append(line);
        }

        assertEquals(expected.length(), doc.getLength());
        assertEquals(expected.toString(), doc.getText(0, doc.getLength()));
    }

    @Test
    public void randomRangeReadsMatchExpected() throws Exception {
        StringBuilder expected = new StringBuilder();
        Random random = new Random(42);
        for (int i = 0; i < 3000; i++) {
            String line = "line " + i + " with unicode éà#+#+ ☃ " + random.nextLong() + "\n";
            doc.insertString(doc.getLength(), line, null);
            expected.append(line);
        }

        for (int t = 0; t < 500; t++) {
            int offset = random.nextInt(doc.getLength());
            int len = random.nextInt(doc.getLength() - offset + 1);
            assertEquals(expected.substring(offset, offset + len), doc.getText(offset, len), "range " + offset + "+" + len);
        }
    }

    @Test
    public void rangeReadAcrossAnchorBoundary() throws Exception {
        // More than ANCHOR_LINES (128) lines so several byte anchors are used
        StringBuilder expected = new StringBuilder();
        for (int i = 0; i < 1000; i++) {
            String line = "ligne numéro " + i + " à ö ☕\n";
            doc.insertString(doc.getLength(), line, null);
            expected.append(line);
        }
        // Read a range starting just before an anchor line and ending after it
        for (int line = 120; line < 900; line += 37) {
            Element root = doc.getDefaultRootElement();
            int offset = root.getElement(line).getStartOffset();
            int end = root.getElement(line + 10).getEndOffset();
            assertEquals(expected.substring(offset, end), doc.getText(offset, end - offset));
        }
    }

    @Test
    public void segmentRead() throws Exception {
        doc.insertString(0, "hello wörld\nsecond line\n", null);
        Segment seg = new Segment();
        doc.getText(6, 5, seg);
        assertEquals("wörld", new String(seg.array, seg.offset, seg.count));
    }

    @Test
    public void elementStructure() throws Exception {
        doc.insertString(0, "aaa\nbb\ncccc\n", null);
        Element root = doc.getDefaultRootElement();
        // 3 newlines -> 4 lines (last one empty)
        assertEquals(4, root.getElementCount());
        assertEquals(0, root.getElement(0).getStartOffset());
        assertEquals(4, root.getElement(0).getEndOffset());
        assertEquals(4, root.getElement(1).getStartOffset());
        assertEquals(7, root.getElement(1).getEndOffset());
        assertEquals(7, root.getElement(2).getStartOffset());
        assertEquals(12, root.getElement(2).getEndOffset());
        assertEquals(12, root.getElement(3).getStartOffset());
        assertEquals(12, root.getElement(3).getEndOffset());
        assertEquals(2, root.getElementIndex(8));
        assertEquals(12, root.getEndOffset());
    }

    @Test
    public void removeAllThenAppendAgain() throws Exception {
        doc.insertString(0, "first run\nsecond line\n", null);
        doc.remove(0, doc.getLength());
        assertEquals(0, doc.getLength());
        assertEquals("", doc.getText(0, 0));

        doc.insertString(0, "new run\n", null);
        assertEquals("new run\n", doc.getText(0, doc.getLength()));
        assertEquals(2, doc.getDefaultRootElement().getElementCount());
    }

    @Test
    public void insertInMiddleRewritesFile() throws Exception {
        doc.insertString(0, "aaa\nccc\n", null);
        doc.insertString(4, "bbb\n", null);
        assertEquals("aaa\nbbb\nccc\n", doc.getText(0, doc.getLength()));
    }

    @Test
    public void removeInMiddleRewritesFile() throws Exception {
        doc.insertString(0, "aaa\nbbb\nccc\n", null);
        doc.remove(4, 4); // removes "bbb\n"
        assertEquals("aaa\nccc\n", doc.getText(0, doc.getLength()));
    }

    @Test
    public void invalidOffsetsThrow() throws Exception {
        doc.insertString(0, "abc\n", null);
        assertThrows(BadLocationException.class, () -> doc.getText(-1, 2));
        assertThrows(BadLocationException.class, () -> doc.getText(0, 5));
        assertThrows(BadLocationException.class, () -> doc.getText(2, 3));
        assertThrows(BadLocationException.class, () -> doc.insertString(10, "x", null));
        assertThrows(BadLocationException.class, () -> doc.remove(3, 2));
    }

    @Test
    public void largeLogStaysFastAndCorrect() throws Exception {
        // 200k lines: reads must only touch the needed range, not the whole file
        StringBuilder expected = new StringBuilder();
        long start = System.nanoTime();
        for (int i = 0; i < 200_000; i++) {
            String line = "2026-01-01 12:00:00 Adding /backup/dir/file-" + i + ".txt\n";
            doc.insertString(doc.getLength(), line, null);
            expected.append(line);
        }
        long appendMs = (System.nanoTime() - start) / 1_000_000;

        assertEquals(expected.length(), doc.getLength());
        assertEquals(expected.toString(), doc.getText(0, doc.getLength()));

        start = System.nanoTime();
        for (int t = 0; t < 1000; t++) {
            int offset = (int) (Math.random() * (doc.getLength() - 100));
            assertEquals(expected.substring(offset, offset + 100), doc.getText(offset, 100));
        }
        long readMs = (System.nanoTime() - start) / 1_000_000;

        assertTrue(appendMs < 30_000, "appending 200k lines took " + appendMs + " ms");
        assertTrue(readMs < 10_000, "1000 random reads took " + readMs + " ms");
    }
}
