package com.sunmiemailprinter.model;

import java.util.Date;

public class Email {
    private String messageId;
    private String from;
    private String subject;
    private String body;
    private Date receivedDate;
    private boolean isHtml;

    public Email() {}

    public Email(String messageId, String from, String subject, String body, Date receivedDate, boolean isHtml) {
        this.messageId = messageId;
        this.from = from;
        this.subject = subject;
        this.body = body;
        this.receivedDate = receivedDate;
        this.isHtml = isHtml;
    }

    // Getters and Setters
    public String getMessageId() { return messageId; }
    public void setMessageId(String messageId) { this.messageId = messageId; }

    public String getFrom() { return from; }
    public void setFrom(String from) { this.from = from; }

    public String getSubject() { return subject; }
    public void setSubject(String subject) { this.subject = subject; }

    public String getBody() { return body; }
    public void setBody(String body) { this.body = body; }

    public Date getReceivedDate() { return receivedDate; }
    public void setReceivedDate(Date receivedDate) { this.receivedDate = receivedDate; }

    public boolean isHtml() { return isHtml; }
    public void setHtml(boolean html) { isHtml = html; }

    @Override
    public String toString() {
        return "Email{" +
                "from='" + from + '\'' +
                ", subject='" + subject + '\'' +
                ", receivedDate=" + receivedDate +
                '}';
    }
}
