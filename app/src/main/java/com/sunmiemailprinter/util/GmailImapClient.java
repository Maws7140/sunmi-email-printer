package com.sunmiemailprinter.util;

import android.util.Log;

import com.sunmiemailprinter.model.Email;

import java.io.IOException;
import java.util.Properties;

import javax.mail.Address;
import javax.mail.BodyPart;
import javax.mail.Flags;
import javax.mail.Folder;
import javax.mail.Message;
import javax.mail.MessagingException;
import javax.mail.Multipart;
import javax.mail.Part;
import javax.mail.Session;
import javax.mail.Store;
import javax.mail.event.MessageCountAdapter;
import javax.mail.event.MessageCountEvent;
import javax.mail.internet.InternetAddress;
import javax.mail.internet.MimeMessage;

import com.sun.mail.imap.IMAPFolder;
import com.sun.mail.imap.IMAPStore;

public class GmailImapClient {

    private static final String TAG = "GmailImapClient";
    
    private static final String IMAP_HOST = "imap.gmail.com";
    private static final int IMAP_PORT = 993;
    
    private String email;
    private String appPassword;
    private IMAPStore store;
    private IMAPFolder inbox;
    private boolean isConnected = false;
    private boolean shouldStop = false;

    public interface EmailListener {
        void onNewEmail(Email email);
        void onConnectionLost(String reason);
        void onConnected();
        void onError(String error);
    }

    private EmailListener listener;

    public GmailImapClient(String email, String appPassword) {
        this.email = email;
        // Remove spaces from app password (Google displays them for readability)
        this.appPassword = appPassword.replace(" ", "");
    }

    public void setListener(EmailListener listener) {
        this.listener = listener;
    }

    /**
     * Connect to Gmail IMAP server
     */
    public boolean connect() throws MessagingException {
        Properties props = new Properties();
        props.setProperty("mail.store.protocol", "imaps");
        props.setProperty("mail.imaps.host", IMAP_HOST);
        props.setProperty("mail.imaps.port", String.valueOf(IMAP_PORT));
        props.setProperty("mail.imaps.ssl.enable", "true");
        props.setProperty("mail.imaps.ssl.trust", "*");
        props.setProperty("mail.imaps.connectiontimeout", "30000");
        props.setProperty("mail.imaps.timeout", "30000");
        
        // Enable IDLE support
        props.setProperty("mail.imaps.usesocketchannels", "false");

        Session session = Session.getInstance(props);
        // session.setDebug(true); // Uncomment for debugging

        store = (IMAPStore) session.getStore("imaps");
        store.connect(IMAP_HOST, email, appPassword);

        inbox = (IMAPFolder) store.getFolder("INBOX");
        inbox.open(Folder.READ_WRITE);

        isConnected = true;
        
        if (listener != null) {
            listener.onConnected();
        }
        
        Log.d(TAG, "Connected to Gmail IMAP");
        return true;
    }

    /**
     * Start monitoring for new emails using IMAP IDLE
     * This method blocks and should be called from a background thread
     */
    public void startIdleMonitoring() {
        if (!isConnected || inbox == null) {
            Log.e(TAG, "Not connected, cannot start monitoring");
            return;
        }

        shouldStop = false;

        // Add message count listener for new emails
        inbox.addMessageCountListener(new MessageCountAdapter() {
            @Override
            public void messagesAdded(MessageCountEvent event) {
                Log.d(TAG, "New messages received: " + event.getMessages().length);
                for (Message message : event.getMessages()) {
                    try {
                        Email email = parseMessage(message);
                        if (listener != null && email != null) {
                            listener.onNewEmail(email);
                        }
                        // Mark as seen
                        message.setFlag(Flags.Flag.SEEN, true);
                    } catch (Exception e) {
                        Log.e(TAG, "Error processing new email", e);
                    }
                }
            }
        });

        // IDLE loop with keep-alive
        while (!shouldStop && isConnected) {
            try {
                Log.d(TAG, "Entering IDLE mode...");
                
                // Check if folder is still open
                if (!inbox.isOpen()) {
                    Log.d(TAG, "Inbox closed, attempting to reopen...");
                    reconnect();
                }
                
                // Enter IDLE mode - this blocks until a new message arrives
                // or the server closes the connection (usually after ~29 minutes for Gmail)
                inbox.idle();
                
            } catch (MessagingException e) {
                if (shouldStop) {
                    break;
                }
                
                String errorMsg = e.getMessage();
                Log.e(TAG, "IDLE error: " + errorMsg, e);
                
                // Try to reconnect
                try {
                    Thread.sleep(5000); // Wait 5 seconds before reconnecting
                    reconnect();
                } catch (Exception re) {
                    Log.e(TAG, "Reconnection failed", re);
                    if (listener != null) {
                        listener.onConnectionLost("Connection lost: " + errorMsg);
                    }
                    break;
                }
            }
        }

        Log.d(TAG, "IDLE monitoring stopped");
    }

    /**
     * Reconnect to the server after connection loss
     */
    private void reconnect() throws MessagingException {
        Log.d(TAG, "Attempting to reconnect...");
        
        try {
            if (inbox != null && inbox.isOpen()) {
                inbox.close(false);
            }
            if (store != null && store.isConnected()) {
                store.close();
            }
        } catch (Exception e) {
            // Ignore cleanup errors
        }

        isConnected = false;
        connect();
    }

    /**
     * Parse a JavaMail Message into our Email model
     */
    private Email parseMessage(Message message) throws MessagingException, IOException {
        Email email = new Email();
        
        // Message ID
        if (message instanceof MimeMessage) {
            email.setMessageId(((MimeMessage) message).getMessageID());
        }
        
        // From
        Address[] fromAddresses = message.getFrom();
        if (fromAddresses != null && fromAddresses.length > 0) {
            Address from = fromAddresses[0];
            if (from instanceof InternetAddress) {
                InternetAddress ia = (InternetAddress) from;
                String personal = ia.getPersonal();
                if (personal != null && !personal.isEmpty()) {
                    email.setFrom(personal + " <" + ia.getAddress() + ">");
                } else {
                    email.setFrom(ia.getAddress());
                }
            } else {
                email.setFrom(from.toString());
            }
        }
        
        // Subject
        email.setSubject(message.getSubject());
        
        // Date
        email.setReceivedDate(message.getReceivedDate());
        
        // Body
        String[] contentResult = getTextContent(message);
        email.setBody(contentResult[0]);
        email.setHtml("true".equals(contentResult[1]));
        
        return email;
    }

    /**
     * Extract text content from a message (handles multipart)
     * Returns [content, isHtml]
     */
    private String[] getTextContent(Part part) throws MessagingException, IOException {
        String contentType = part.getContentType();
        
        if (part.isMimeType("text/plain")) {
            return new String[]{(String) part.getContent(), "false"};
        }
        
        if (part.isMimeType("text/html")) {
            return new String[]{(String) part.getContent(), "true"};
        }
        
        if (part.isMimeType("multipart/*")) {
            Multipart multipart = (Multipart) part.getContent();
            String plainText = null;
            String htmlText = null;
            
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart bodyPart = multipart.getBodyPart(i);
                String[] result = getTextContent(bodyPart);
                
                if (result[0] != null) {
                    if ("false".equals(result[1])) {
                        plainText = result[0];
                    } else {
                        htmlText = result[0];
                    }
                }
            }
            
            // Prefer plain text over HTML
            if (plainText != null) {
                return new String[]{plainText, "false"};
            }
            if (htmlText != null) {
                return new String[]{htmlText, "true"};
            }
        }
        
        return new String[]{"[Unable to extract content]", "false"};
    }

    /**
     * Test the connection with given credentials
     */
    public static boolean testConnection(String email, String appPassword) {
        try {
            GmailImapClient client = new GmailImapClient(email, appPassword);
            boolean result = client.connect();
            client.disconnect();
            return result;
        } catch (Exception e) {
            Log.e(TAG, "Connection test failed", e);
            return false;
        }
    }

    /**
     * Stop monitoring and disconnect
     */
    public void stop() {
        shouldStop = true;
        
        // Interrupt IDLE by doing a NOOP
        if (inbox != null && inbox.isOpen()) {
            try {
                // This will interrupt the idle() call
                inbox.getMessageCount();
            } catch (Exception e) {
                // Ignore
            }
        }
    }

    /**
     * Disconnect from the server
     */
    public void disconnect() {
        shouldStop = true;
        isConnected = false;
        
        try {
            if (inbox != null && inbox.isOpen()) {
                inbox.close(false);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error closing inbox", e);
        }
        
        try {
            if (store != null && store.isConnected()) {
                store.close();
            }
        } catch (Exception e) {
            Log.e(TAG, "Error closing store", e);
        }
        
        Log.d(TAG, "Disconnected from Gmail IMAP");
    }

    public boolean isConnected() {
        return isConnected && store != null && store.isConnected();
    }
}
