package com.inspien.eai.client;

import com.inspien.eai.config.FtpProperties;
import java.io.ByteArrayInputStream;
import java.io.Closeable;
import java.io.IOException;
import java.time.Duration;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.apache.commons.net.ftp.FTP;
import org.apache.commons.net.ftp.FTPClient;
import org.apache.commons.net.ftp.FTPReply;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class FtpUploader {

    private static final int TIMEOUT_MILLIS = 15_000;

    private final FtpProperties ftp;

    public Session open() throws IOException {
        FTPClient client = new FTPClient();
        client.setControlEncoding("UTF-8");
        client.setConnectTimeout(TIMEOUT_MILLIS);
        client.setDefaultTimeout(TIMEOUT_MILLIS);
        client.setDataTimeout(Duration.ofMillis(TIMEOUT_MILLIS));
        Session session = new Session(client);
        try {
            client.connect(ftp.getHost(), ftp.getPort());
            if (!FTPReply.isPositiveCompletion(client.getReplyCode())) {
                throw new IOException("FTP connect refused: " + client.getReplyString().trim());
            }
            if (!client.login(ftp.getUser(), ftp.getPassword())) {
                throw new IOException("FTP login failed: " + client.getReplyString().trim());
            }
            client.sendCommand("OPTS UTF8 ON");
            client.enterLocalPassiveMode();
            client.setFileType(FTP.BINARY_FILE_TYPE);
            if (!client.changeWorkingDirectory(ftp.getDir())) {
                throw new IOException("FTP directory not found: " + ftp.getDir());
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
            }
            try {
                client.disconnect();
            } catch (IOException ignored) {
            }
        }
    }
}
