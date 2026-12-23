package ca.pgon.saviorgui.GUI;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.Reader;
import java.nio.ByteBuffer;
import java.nio.channels.Channels;
import java.nio.channels.FileChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.Arrays;
import java.util.EventListener;
import java.util.HashMap;
import java.util.Map;

import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.event.EventListenerList;
import javax.swing.event.UndoableEditListener;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.Document;
import javax.swing.text.Element;
import javax.swing.text.Position;
import javax.swing.text.Segment;
import javax.swing.text.SimpleAttributeSet;

/**
 * A Swing {@link Document} that stores its content in a file instead of in memory. Lines are appended live to the
 * file and any range is read back from the file on demand, so memory usage stays bounded (a small line index, about
 * 8 bytes per line) no matter how many lines are logged. Used for the log views of Savior, which can grow to
 * millions of lines during a big backup.
 * <p>
 * The file must be empty when the document is created. Only appends at the end are efficient; other edits rewrite
 * the whole file. All methods are synchronized, so appending from the engine thread while the EDT paints is safe.
 */
public class FileBackedDocument implements Document {

    /** Number of lines between two byte-offset anchors in the index. */
    private static final int ANCHOR_LINES = 128;

    /** {@link Document#getLength()} returns an int, so cap the total amount of chars. */
    private static final long MAX_CHARS = Integer.MAX_VALUE - 8L;

    private final Object lock = new Object();
    private final Path file;
    private final FileChannel channel;
    private final EventListenerList listenerList = new EventListenerList();
    private final Map<Object, Object> properties = new HashMap<>();
    private final AttributeSet emptyAttributes = new SimpleAttributeSet();

    private long totalChars;
    private long totalBytes;
    private long[] lineStartChars = new long[1024]; // char offset of the start of each line
    private int lineCount = 1;
    private long[] byteAnchors = new long[16]; // byteAnchors[k] = byte offset of the start of line k * ANCHOR_LINES

    private final Element rootElement = new Element() {
        @Override
        public int getElementCount() {
            synchronized (lock) {
                return lineCount;
            }
        }

        @Override
        public Element getElement(int index) {
            synchronized (lock) {
                if (index < 0 || index >= lineCount) {
                    throw new IndexOutOfBoundsException("index: " + index);
                }
                return new LineElement(index);
            }
        }

        @Override
        public int getElementIndex(int offset) {
            synchronized (lock) {
                return findLineUnlocked(offset);
            }
        }

        @Override
        public boolean isLeaf() {
            return false;
        }

        @Override
        public String getName() {
            return "section";
        }

        @Override
        public int getStartOffset() {
            return 0;
        }

        @Override
        public int getEndOffset() {
            synchronized (lock) {
                return (int) totalChars;
            }
        }

        @Override
        public AttributeSet getAttributes() {
            return emptyAttributes;
        }

        @Override
        public Element getParentElement() {
            return null;
        }

        @Override
        public Document getDocument() {
            return FileBackedDocument.this;
        }
    };

    public FileBackedDocument(Path file) throws IOException {
        this.file = file;
        channel = FileChannel.open(file, StandardOpenOption.CREATE, StandardOpenOption.READ, StandardOpenOption.WRITE, StandardOpenOption.TRUNCATE_EXISTING);
        lineStartChars[0] = 0;
        byteAnchors[0] = 0;
    }

    public Path getFile() {
        return file;
    }

    public void close() throws IOException {
        synchronized (lock) {
            channel.close();
        }
    }

    @Override
    public int getLength() {
        synchronized (lock) {
            return (int) totalChars;
        }
    }

    @Override
    public void insertString(int offset, String str, AttributeSet a) throws BadLocationException {
        if (str == null || str.isEmpty()) {
            return;
        }
        synchronized (lock) {
            checkOffsetUnlocked(offset, 0);
            long len = Math.min(str.length(), MAX_CHARS - totalChars);
            if (len <= 0) {
                return; // log is full (about 2 GB of text), drop the rest
            }
            String toInsert = len == str.length() ? str : str.substring(0, (int) len);
            try {
                if (offset == totalChars) {
                    appendUnlocked(toInsert);
                } else {
                    // Rare (never used by the GUI): read all, splice, rewrite
                    String all = readCharsUnlocked(0, (int) totalChars);
                    rewriteUnlocked(all.substring(0, offset) + toInsert + all.substring(offset));
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to write log file " + file, e);
            }
            fireInsertUpdate(offset, toInsert.length());
        }
    }

    @Override
    public void remove(int offset, int len) throws BadLocationException {
        if (len == 0) {
            return;
        }
        synchronized (lock) {
            checkOffsetUnlocked(offset, len);
            try {
                if (offset == 0 && len == totalChars) {
                    truncateUnlocked();
                } else {
                    // Rare (never used by the GUI): read all, splice, rewrite
                    String all = readCharsUnlocked(0, (int) totalChars);
                    rewriteUnlocked(all.substring(0, offset) + all.substring(offset + len));
                }
            } catch (IOException e) {
                throw new IllegalStateException("Failed to write log file " + file, e);
            }
            fireRemoveUpdate(offset, len);
        }
    }

    @Override
    public String getText(int offset, int length) throws BadLocationException {
        synchronized (lock) {
            checkOffsetUnlocked(offset, length);
            if (length == 0) {
                return "";
            }
            try {
                return readCharsUnlocked(offset, length);
            } catch (IOException e) {
                throw new IllegalStateException("Failed to read log file " + file, e);
            }
        }
    }

    @Override
    public void getText(int offset, int length, Segment txt) throws BadLocationException {
        String s = getText(offset, length);
        txt.array = s.toCharArray();
        txt.offset = 0;
        txt.count = txt.array.length;
        txt.setPartialReturn(false);
    }

    @Override
    public Position createPosition(int offs) throws BadLocationException {
        synchronized (lock) {
            checkOffsetUnlocked(offs, 0);
            return new SimplePosition(offs);
        }
    }

    @Override
    public Position getStartPosition() {
        return new SimplePosition(0);
    }

    @Override
    public Position getEndPosition() {
        synchronized (lock) {
            return new SimplePosition((int) totalChars);
        }
    }

    @Override
    public Element getDefaultRootElement() {
        return rootElement;
    }

    @Override
    public Element[] getRootElements() {
        return new Element[] { rootElement };
    }

    @Override
    public void render(Runnable r) {
        r.run();
    }

    @Override
    public Object getProperty(Object key) {
        synchronized (lock) {
            return properties.get(key);
        }
    }

    @Override
    public void putProperty(Object key, Object value) {
        synchronized (lock) {
            properties.put(key, value);
        }
    }

    @Override
    public void addDocumentListener(DocumentListener listener) {
        listenerList.add(DocumentListener.class, listener);
    }

    @Override
    public void removeDocumentListener(DocumentListener listener) {
        listenerList.remove(DocumentListener.class, listener);
    }

    @Override
    public void addUndoableEditListener(UndoableEditListener listener) {
        listenerList.add(UndoableEditListener.class, listener);
    }

    @Override
    public void removeUndoableEditListener(UndoableEditListener listener) {
        listenerList.remove(UndoableEditListener.class, listener);
    }

    public <T extends EventListener> T[] getListeners(Class<T> listenerType) {
        return listenerList.getListeners(listenerType);
    }

    private void checkOffsetUnlocked(long offset, long len) throws BadLocationException {
        if (offset < 0 || len < 0 || offset + len > totalChars) {
            throw new BadLocationException("Invalid offset " + offset + " + length " + len + " (document length " + totalChars + ")", (int) offset);
        }
    }

    /**
     * Appends at the end of the file and updates the line index. Caller must hold {@link #lock}.
     *
     * @param str the string to append
     * @throws IOException if writing to the file fails
     */
    private void appendUnlocked(String str) throws IOException {
        long charBase = totalChars;
        long byteBase = totalBytes;

        // Encode segment by segment (split on '\n') so the byte offset of each new line is known exactly,
        // even with multi-byte chars or unpaired surrogates
        ByteArrayOutputStream bout = new ByteArrayOutputStream(str.length() + 16);
        int segStart = 0;
        for (int i = 0; i <= str.length(); i++) {
            if (i == str.length() || str.charAt(i) == '\n') {
                if (i > segStart) {
                    byte[] seg = str.substring(segStart, i).getBytes(StandardCharsets.UTF_8);
                    bout.write(seg, 0, seg.length);
                }
                if (i < str.length()) {
                    bout.write('\n');
                    addLineStartUnlocked(charBase + i + 1, byteBase + bout.size());
                }
                segStart = i + 1;
            }
        }

        byte[] bytes = bout.toByteArray();
        ByteBuffer buf = ByteBuffer.wrap(bytes);
        channel.position(byteBase);
        while (buf.hasRemaining()) {
            channel.write(buf);
        }
        totalBytes = byteBase + bytes.length;
        totalChars = charBase + str.length();
    }

    private void addLineStartUnlocked(long charOff, long byteOff) {
        if (lineCount == lineStartChars.length) {
            lineStartChars = Arrays.copyOf(lineStartChars, lineStartChars.length * 2);
        }
        int idx = lineCount;
        lineStartChars[idx] = charOff;
        lineCount++;
        int anchorIdx = idx / ANCHOR_LINES;
        if (anchorIdx == byteAnchors.length) {
            byteAnchors = Arrays.copyOf(byteAnchors, byteAnchors.length * 2);
        }
        if (idx % ANCHOR_LINES == 0) {
            byteAnchors[anchorIdx] = byteOff;
        }
    }

    private void truncateUnlocked() throws IOException {
        channel.truncate(0);
        channel.position(0);
        totalChars = 0;
        totalBytes = 0;
        lineCount = 1;
        lineStartChars[0] = 0;
        byteAnchors[0] = 0;
    }

    private void rewriteUnlocked(String all) throws IOException {
        truncateUnlocked();
        appendUnlocked(all);
    }

    /**
     * Reads {@code len} chars starting at {@code fromChar} from the file. Only reads from the nearest byte anchor
     * before the requested line, so the amount read is proportional to the requested range, not to the file size.
     * Caller must hold {@link #lock}.
     *
     * @param fromChar the char offset to start reading from
     * @param len the number of chars to read
     * @return the read chars
     * @throws IOException if reading from the file fails
     */
    private String readCharsUnlocked(long fromChar, int len) throws IOException {
        int line = findLineUnlocked(fromChar);
        int anchorIdx = line / ANCHOR_LINES;
        long bytePos = byteAnchors[anchorIdx];
        long charBase = lineStartChars[anchorIdx * ANCHOR_LINES];
        int need = (int) (fromChar + len - charBase);

        StringBuilder sb = new StringBuilder(Math.max(16, need));
        channel.position(bytePos);
        Reader reader = Channels.newReader(channel, StandardCharsets.UTF_8.newDecoder(), -1);
        char[] buf = new char[4096];
        while (sb.length() < need) {
            int n = reader.read(buf);
            if (n == -1) {
                break;
            }
            sb.append(buf, 0, n);
        }
        int start = (int) (fromChar - charBase);
        int end = Math.min(start + len, sb.length());
        return sb.substring(start, end);
    }

    /**
     * Returns the index of the line containing {@code charOff}. Caller must hold {@link #lock}.
     *
     * @param charOff the char offset to locate
     * @return the index of the line containing {@code charOff}
     */
    private int findLineUnlocked(long charOff) {
        int lo = 0;
        int hi = lineCount - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (lineStartChars[mid] <= charOff) {
                lo = mid;
            } else {
                hi = mid - 1;
            }
        }
        return lo;
    }

    private void fireInsertUpdate(int offset, int length) {
        DocumentEvent event = new LogDocumentEvent(offset, length, DocumentEvent.EventType.INSERT);
        for (DocumentListener l : listenerList.getListeners(DocumentListener.class)) {
            l.insertUpdate(event);
        }
    }

    private void fireRemoveUpdate(int offset, int length) {
        DocumentEvent event = new LogDocumentEvent(offset, length, DocumentEvent.EventType.REMOVE);
        for (DocumentListener l : listenerList.getListeners(DocumentListener.class)) {
            l.removeUpdate(event);
        }
    }

    private class SimplePosition implements Position {
        private final int offset;

        SimplePosition(int offset) {
            this.offset = offset;
        }

        @Override
        public int getOffset() {
            synchronized (lock) {
                return (int) Math.min(offset, totalChars);
            }
        }
    }

    private class LineElement implements Element {
        private final int index;

        LineElement(int index) {
            this.index = index;
        }

        @Override
        public int getStartOffset() {
            synchronized (lock) {
                return (int) lineStartChars[index];
            }
        }

        @Override
        public int getEndOffset() {
            synchronized (lock) {
                return index + 1 < lineCount ? (int) lineStartChars[index + 1] : (int) totalChars;
            }
        }

        @Override
        public int getElementCount() {
            return 0;
        }

        @Override
        public Element getElement(int i) {
            throw new IndexOutOfBoundsException("index: " + i);
        }

        @Override
        public int getElementIndex(int offset) {
            return 0;
        }

        @Override
        public boolean isLeaf() {
            return true;
        }

        @Override
        public String getName() {
            return "line";
        }

        @Override
        public AttributeSet getAttributes() {
            return emptyAttributes;
        }

        @Override
        public Element getParentElement() {
            return rootElement;
        }

        @Override
        public Document getDocument() {
            return FileBackedDocument.this;
        }
    }

    private class LogDocumentEvent implements DocumentEvent {
        private final int offset;
        private final int length;
        private final EventType type;

        LogDocumentEvent(int offset, int length, EventType type) {
            this.offset = offset;
            this.length = length;
            this.type = type;
        }

        @Override
        public int getOffset() {
            return offset;
        }

        @Override
        public int getLength() {
            return length;
        }

        @Override
        public EventType getType() {
            return type;
        }

        @Override
        public ElementChange getChange(Element elem) {
            return null;
        }

        @Override
        public Document getDocument() {
            return FileBackedDocument.this;
        }
    }
}
