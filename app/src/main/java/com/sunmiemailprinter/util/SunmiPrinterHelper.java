package com.sunmiemailprinter.util;

import android.content.Context;
import android.graphics.Bitmap;
import android.os.RemoteException;
import android.util.Log;

import com.sunmi.peripheral.printer.InnerPrinterCallback;
import com.sunmi.peripheral.printer.InnerPrinterException;
import com.sunmi.peripheral.printer.InnerPrinterManager;
import com.sunmi.peripheral.printer.SunmiPrinterService;

import com.sunmiemailprinter.model.Email;

import org.jsoup.Jsoup;

import java.text.SimpleDateFormat;
import java.util.Locale;

public class SunmiPrinterHelper {

    private static final String TAG = "SunmiPrinterHelper";

    public static final int STATE_NONE = 0;
    public static final int STATE_CONNECTED = 1;
    public static final int STATE_NO_PRINTER = 2;

    private static SunmiPrinterHelper instance;
    private SunmiPrinterService printerService;
    private int printerState = STATE_NONE;
    private Context context;

    public interface PrintCallback {
        void onSuccess();
        void onError(String message);
    }

    private SunmiPrinterHelper() {}

    public static synchronized SunmiPrinterHelper getInstance() {
        if (instance == null) {
            instance = new SunmiPrinterHelper();
        }
        return instance;
    }

    public void init(Context context) {
        this.context = context.getApplicationContext();
        bindPrinterService();
    }

    private void bindPrinterService() {
        try {
            boolean result = InnerPrinterManager.getInstance().bindService(context, innerPrinterCallback);
            if (!result) {
                printerState = STATE_NO_PRINTER;
                Log.e(TAG, "No Sunmi printer found");
            }
        } catch (InnerPrinterException e) {
            Log.e(TAG, "Error binding printer service", e);
            printerState = STATE_NO_PRINTER;
        }
    }

    private final InnerPrinterCallback innerPrinterCallback = new InnerPrinterCallback() {
        @Override
        protected void onConnected(SunmiPrinterService service) {
            printerService = service;
            printerState = STATE_CONNECTED;
            Log.d(TAG, "Printer service connected");
        }

        @Override
        protected void onDisconnected() {
            printerService = null;
            printerState = STATE_NONE;
            Log.d(TAG, "Printer service disconnected");
        }
    };

    public boolean isPrinterReady() {
        return printerState == STATE_CONNECTED && printerService != null;
    }

    public int getPrinterState() {
        return printerState;
    }

    public String getPrinterStatus() {
        if (printerService == null) {
            return "Printer not connected";
        }
        try {
            int status = printerService.updatePrinterState();
            switch (status) {
                case 1: return "Ready";
                case 2: return "Preparing...";
                case 3: return "Communication error";
                case 4: return "Out of paper";
                case 5: return "Overheated";
                case 6: return "Cover open";
                case 7: return "Paper cutter error";
                case 8: return "Paper cutter recovered";
                case 9: return "Black mark not found";
                case 505: return "No printer detected";
                case 507: return "Firmware update in progress";
                default: return "Unknown status: " + status;
            }
        } catch (RemoteException e) {
            return "Error: " + e.getMessage();
        }
    }

    /**
     * Print an email with formatting for thermal receipt paper
     */
    public void printEmail(Email email, PreferencesManager prefs, PrintCallback callback) {
        if (!isPrinterReady()) {
            if (callback != null) {
                callback.onError("Printer not ready: " + getPrinterStatus());
            }
            return;
        }

        try {
            printerService.printerInit(null);

            // Print header separator
            printDivider();

            // Print NEW EMAIL header
            printerService.setAlignment(1, null); // Center
            printerService.printTextWithFont("*** NEW EMAIL ***\n", null, 28, null);
            
            printerService.setAlignment(0, null); // Left align

            // Print date/time
            if (prefs.shouldPrintDate() && email.getReceivedDate() != null) {
                SimpleDateFormat sdf = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault());
                printerService.printTextWithFont("Date: " + sdf.format(email.getReceivedDate()) + "\n", null, 22, null);
            }

            // Print sender
            if (prefs.shouldPrintSender() && email.getFrom() != null) {
                String from = email.getFrom();
                if (from.length() > 40) {
                    from = from.substring(0, 37) + "...";
                }
                printerService.printTextWithFont("From: " + from + "\n", null, 22, null);
            }

            // Print subject
            if (prefs.shouldPrintSubject() && email.getSubject() != null) {
                printerService.printTextWithFont("Subject: " + email.getSubject() + "\n", null, 24, null);
            }

            // Print divider before body
            printThinDivider();

            // Print body
            if (prefs.shouldPrintBody() && email.getBody() != null) {
                String body = email.getBody();
                
                // Convert HTML to plain text if needed
                if (email.isHtml()) {
                    body = htmlToPlainText(body);
                }
                
                // Truncate if needed
                int maxLength = prefs.getMaxBodyLength();
                if (body.length() > maxLength) {
                    body = body.substring(0, maxLength) + "\n\n[...truncated...]";
                }
                
                printerService.printTextWithFont(body + "\n", null, 22, null);
            }

            // Print footer separator
            printDivider();

            // Feed and cut paper
            printerService.lineWrap(4, null);
            
            // Cut paper if supported (V2 Pro has auto-cutter)
            try {
                printerService.cutPaper(null);
            } catch (Exception e) {
                // Device might not support cutting, ignore
                Log.d(TAG, "Paper cut not supported or failed");
            }

            if (callback != null) {
                callback.onSuccess();
            }

        } catch (RemoteException e) {
            Log.e(TAG, "Print error", e);
            if (callback != null) {
                callback.onError("Print error: " + e.getMessage());
            }
        }
    }

    private void printDivider() throws RemoteException {
        printerService.printTextWithFont("================================\n", null, 22, null);
    }

    private void printThinDivider() throws RemoteException {
        printerService.printTextWithFont("--------------------------------\n", null, 22, null);
    }

    /**
     * Convert HTML content to plain text for printing
     */
    private String htmlToPlainText(String html) {
        if (html == null || html.isEmpty()) {
            return "";
        }
        try {
            // Use Jsoup to parse HTML and extract text
            String text = Jsoup.parse(html).text();
            // Clean up excessive whitespace
            text = text.replaceAll("\\s+", " ").trim();
            // Add line breaks for readability (every ~40 chars at word boundary)
            StringBuilder formatted = new StringBuilder();
            int lineLength = 0;
            for (String word : text.split(" ")) {
                if (lineLength + word.length() > 38) {
                    formatted.append("\n");
                    lineLength = 0;
                }
                formatted.append(word).append(" ");
                lineLength += word.length() + 1;
            }
            return formatted.toString().trim();
        } catch (Exception e) {
            // Fallback: just strip HTML tags
            return html.replaceAll("<[^>]*>", "").replaceAll("\\s+", " ").trim();
        }
    }

    /**
     * Print a test page
     */
    public void printTestPage(PrintCallback callback) {
        if (!isPrinterReady()) {
            if (callback != null) {
                callback.onError("Printer not ready: " + getPrinterStatus());
            }
            return;
        }

        try {
            printerService.printerInit(null);
            
            printerService.setAlignment(1, null);
            printerService.printTextWithFont("=== SUNMI EMAIL PRINTER ===\n", null, 28, null);
            printerService.printTextWithFont("Test Print\n\n", null, 24, null);
            
            printerService.setAlignment(0, null);
            printerService.printTextWithFont("Printer Status: " + getPrinterStatus() + "\n", null, 22, null);
            printerService.printTextWithFont("If you can read this, the\nprinter is working correctly!\n", null, 22, null);
            
            printerService.printTextWithFont("\n================================\n", null, 22, null);
            
            printerService.lineWrap(4, null);

            if (callback != null) {
                callback.onSuccess();
            }

        } catch (RemoteException e) {
            Log.e(TAG, "Test print error", e);
            if (callback != null) {
                callback.onError("Test print error: " + e.getMessage());
            }
        }
    }

    public void destroy() {
        try {
            if (context != null) {
                InnerPrinterManager.getInstance().unBindService(context, innerPrinterCallback);
            }
        } catch (Exception e) {
            Log.e(TAG, "Error unbinding printer service", e);
        }
        printerService = null;
        printerState = STATE_NONE;
    }
}
