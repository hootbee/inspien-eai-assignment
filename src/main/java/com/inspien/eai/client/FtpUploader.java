package com.inspien.eai.client;

import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Transport to the accounting FTP server (commons-net). The account may only list
 * and upload new files: no download, overwrite, rename or delete.
 *
 * Usage: try (FtpUploader.Session s = uploader.open()) { s.listFileNames(); s.upload(...); }
 * One session = one connection, reused for a whole batch of files.
 */
@Component
public class FtpUploader {

    private static final int TIMEOUT_MILLIS = 15_000;

    private final String host;
    private final int port;
    private final String user;
    private final String password;
    private final String directory;

    public FtpUploader(@Value("${ftp.host}") String host, @Value("${ftp.port}") int port,
                       @Value("${ftp.user}") String user, @Value("${ftp.password}") String password,
                       @Value("${ftp.dir}") String directory) {
        this.host = host;
        this.port = port;
        this.user = user;
        this.password = password;
        this.directory = directory;
    }

    public Session open() throws IOException {
        FTPClient client = new FTPClient();
        client.setControlEncoding("UTF-8"); // Korean file names; the server advertises UTF8
        client.setConnectTimeout(TIMEOUT_MILLIS);
        client.setDefaultTimeout(TIMEOUT_MILLIS);                   // control connection (commands)
        client.setDataTimeout(Duration.ofMillis(TIMEOUT_MILLIS)); // data connection (list, upload): no timeout by default
        Session session = new Session(client);
        try {
            client.connect(host, port);
            if (!FTPReply.isPositiveCompletion(client.getReplyCode())) {
                throw new IOException("FTP connect refused: " + client.getReplyString().trim());
            }
            if (!client.login(user, password)) {
                throw new IOException("FTP login failed: " + client.getReplyString().trim());
            }
            client.sendCommand("OPTS UTF8 ON");
            client.enterLocalPassiveMode();
            client.setFileType(FTP.BINARY_FILE_TYPE); // send bytes as-is, no line-ending conversion
            if (!client.changeWorkingDirectory(directory)) {
                throw new IOException("FTP directory not found: " + directory);
            }
            return session;
        } catch (IOException e) {
            session.close();
            throw e;
        }
    }

    public static final class Session implements Closeable {

        private final FTPClient client;

        private Session(FTPClient client) {
            this.client = client;
        }

        public Set<String> listFileNames() throws IOException {
            String[] names = client.listNames();
            if (names == null) {
                throw new IOException("FTP list failed: " + client.getReplyString().trim());
            }
            return new HashSet<>(Arrays.asList(names));
        }

        /** Fails when the server refuses, e.g. because the name already exists. */
        public void upload(String fileName, byte[] content) throws IOException {
            if (!client.storeFile(fileName, new ByteArrayInputStream(content))) {
                throw new IOException("FTP upload refused for " + fileName + ": " + client.getReplyString().trim());
            }
        }

        @Override
        public void close() {
            if (!client.isConnected()) {
                return;
            }
            try {
                client.logout();
            } catch (IOException ignored) {
                // connection may already be broken; disconnect below still frees the socket
            }
            try {
                client.disconnect();
            } catch (IOException ignored) {
                // nothing more to free
            }
        }
    }
}
