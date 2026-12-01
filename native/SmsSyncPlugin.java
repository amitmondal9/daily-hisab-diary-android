package com.amitmondal.dailyhisab;

import android.Manifest;
import android.database.Cursor;
import android.provider.Telephony;
import com.getcapacitor.JSArray;
import com.getcapacitor.JSObject;
import com.getcapacitor.PermissionState;
import com.getcapacitor.Plugin;
import com.getcapacitor.PluginCall;
import com.getcapacitor.PluginMethod;
import com.getcapacitor.annotation.CapacitorPlugin;
import com.getcapacitor.annotation.Permission;
import com.getcapacitor.annotation.PermissionCallback;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@CapacitorPlugin(
    name = "SmsSync",
    permissions = {@Permission(alias = "sms", strings = {Manifest.permission.READ_SMS})}
)
public class SmsSyncPlugin extends Plugin {
    private static final Pattern AMOUNT = Pattern.compile("(?i)(?:₹|INR|Rs\\.?)[\\s:]*([0-9,]+(?:\\.[0-9]{1,2})?)");
    private static final Pattern FINANCIAL = Pattern.compile("(?i)\\b(debit(?:ed)?|spent|paid|purchase|withdrawn|credit(?:ed)?|received|deposited)\\b");
    private static final Pattern INCOME = Pattern.compile("(?i)\\b(credit(?:ed)?|received|deposited)\\b");
    private static final Pattern OTP = Pattern.compile("(?i)\\b(otp|one[ -]?time password|verification code)\\b");

    @PluginMethod
    public void readFinancialSms(PluginCall call) {
        if (getPermissionState("sms") != PermissionState.GRANTED) {
            requestPermissionForAlias("sms", call, "smsPermissionCallback");
            return;
        }
        readSms(call);
    }

    @PermissionCallback
    private void smsPermissionCallback(PluginCall call) {
        if (getPermissionState("sms") == PermissionState.GRANTED) readSms(call);
        else call.reject("SMS permission is required to scan bank transactions.", "permission-denied");
    }

    private void readSms(PluginCall call) {
        JSArray transactions = new JSArray();
        long since = System.currentTimeMillis() - (90L * 24 * 60 * 60 * 1000);
        String[] projection = {Telephony.Sms._ID, Telephony.Sms.ADDRESS, Telephony.Sms.BODY, Telephony.Sms.DATE};
        try (Cursor cursor = getContext().getContentResolver().query(
                Telephony.Sms.Inbox.CONTENT_URI, projection, Telephony.Sms.DATE + ">?",
                new String[]{String.valueOf(since)}, Telephony.Sms.DATE + " DESC")) {
            if (cursor == null) { call.reject("Unable to read SMS inbox."); return; }
            int count = 0;
            while (cursor.moveToNext() && count < 250) {
                String body = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.BODY));
                if (body == null || OTP.matcher(body).find() || !FINANCIAL.matcher(body).find()) continue;
                Matcher amountMatch = AMOUNT.matcher(body);
                if (!amountMatch.find()) continue;
                double amount;
                try { amount = Double.parseDouble(amountMatch.group(1).replace(",", "")); }
                catch (Exception ignored) { continue; }
                if (amount <= 0) continue;
                long smsDate = cursor.getLong(cursor.getColumnIndexOrThrow(Telephony.Sms.DATE));
                String sender = cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms.ADDRESS));
                boolean income = INCOME.matcher(body).find();
                JSObject item = new JSObject();
                item.put("sourceId", "sms_" + cursor.getString(cursor.getColumnIndexOrThrow(Telephony.Sms._ID)));
                item.put("amount", amount);
                item.put("type", income ? "income" : "expense");
                item.put("date", new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(smsDate)));
                item.put("category", income ? "Other Income" : detectCategory(body));
                item.put("payment", "Bank");
                item.put("note", safeSender(sender) + " SMS transaction");
                transactions.put(item);
                count++;
            }
            JSObject result = new JSObject();
            result.put("transactions", transactions);
            call.resolve(result);
        } catch (SecurityException e) {
            call.reject("SMS permission was denied.", "permission-denied", e);
        } catch (Exception e) {
            call.reject("Could not scan transaction SMS.", "sms-scan-failed", e);
        }
    }

    private String detectCategory(String body) {
        String text = body.toLowerCase(Locale.US);
        if (text.matches(".*(zomato|swiggy|restaurant|food|cafe).*")) return "Food";
        if (text.matches(".*(uber|ola|fuel|petrol|diesel|metro|railway).*")) return "Transport";
        if (text.matches(".*(amazon|flipkart|myntra|shopping|store).*")) return "Shopping";
        if (text.matches(".*(electric|recharge|broadband|utility|bill).*")) return "Bills";
        if (text.matches(".*(hospital|pharmacy|medical|medicine).*")) return "Medical";
        return "Other Expense";
    }

    private String safeSender(String sender) {
        if (sender == null || sender.isBlank()) return "Bank";
        String cleaned = sender.replaceAll("[^A-Za-z0-9-]", "");
        return cleaned.length() > 24 ? cleaned.substring(0, 24) : cleaned;
    }
}
