package com.wallet.services;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.wallet.models.Transaction;
import com.wallet.models.TransactionType;
import com.wallet.models.Wallet;
import org.apache.http.HttpResponse;
import org.apache.http.NameValuePair;
import org.apache.http.client.HttpClient;
import org.apache.http.client.entity.UrlEncodedFormEntity;
import org.apache.http.client.methods.HttpPost;
import org.apache.http.impl.client.HttpClientBuilder;
import org.apache.http.message.BasicNameValuePair;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.security.InvalidKeyException;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.UUID;

@Service
public class InterswitchPaymentService {

    @Value("${interswitch.client-id}")
    private String clientId;

    @Value("${interswitch.client-secret}")
    private String clientSecret;

    @Value("${interswitch.terminal-id}")
    private String terminalId;

    @Value("${interswitch.payment-url}")
    private String paymentUrl;

    @Autowired
    private TransactionService transactionService;

    @Autowired
    private WalletService walletService;

    private static final String CHARSET = "UTF-8";
    private static final String HMAC_SHA512 = "HmacSHA512";

    // Generate payment parameters and return payment URL
    public String initiatePayment(BigDecimal amount, String currency, String customerEmail, String returnUrl, String reference) throws Exception {
        // Create a payment request to Interswitch
        HttpClient httpClient = HttpClientBuilder.create().build();
        HttpPost post = new HttpPost(paymentUrl + "charge");

        // Generate signature
        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        String nonce = UUID.randomUUID().toString();
        String signature = generateSignature(amount.toString(), currency, customerEmail, returnUrl, reference, timestamp, nonce);

        List<NameValuePair> params = new ArrayList<>();
        params.add(new BasicNameValuePair("client_id", clientId));
        params.add(new BasicNameValuePair("amount", amount.toString()));
        params.add(new BasicNameValuePair("currency", currency));
        params.add(new BasicNameValuePair("customer_email", customerEmail));
        params.add(new BasicNameValuePair("return_url", returnUrl));
        params.add(new BasicNameValuePair("reference", reference));
        params.add(new BasicNameValuePair("terminal_id", terminalId));
        params.add(new BasicNameValuePair("timestamp", timestamp));
        params.add(new BasicNameValuePair("nonce", nonce));
        params.add(new BasicNameValuePair("signature", signature));

        post.setEntity(new UrlEncodedFormEntity(params, CHARSET));

        HttpResponse response = httpClient.execute(post);
        ObjectMapper mapper = new ObjectMapper();
        JsonNode responseNode = mapper.readTree(response.getEntity().getContent());

        // Check if payment was initiated successfully
        if (responseNode.has("response_code") && "00".equals(responseNode.get("response_code").asText())) {
            return responseNode.get("payment_url").asText();
        } else {
            throw new Exception("Payment initiation failed: " + responseNode.get("message").asText());
        }
    }

    // Verify payment with Interswitch
    public boolean verifyPayment(String reference) throws Exception {
        HttpClient httpClient = HttpClientBuilder.create().build();
        HttpPost post = new HttpPost(paymentUrl + "verify");

        String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
        String nonce = UUID.randomUUID().toString();
        String signature = generateSignature(reference, timestamp, nonce);

        List<NameValuePair> params = new ArrayList<>();
        params.add(new BasicNameValuePair("client_id", clientId));
        params.add(new BasicNameValuePair("reference", reference));
        params.add(new BasicNameValuePair("timestamp", timestamp));
        params.add(new BasicNameValuePair("nonce", nonce));
        params.add(new BasicNameValuePair("signature", signature));

        post.setEntity(new UrlEncodedFormEntity(params, CHARSET));

        HttpResponse response = httpClient.execute(post);
        ObjectMapper mapper = new ObjectMapper();
        JsonNode responseNode = mapper.readTree(response.getEntity().getContent());

        // Check if payment was successful
        return responseNode.has("response_code") && "00".equals(responseNode.get("response_code").asText());
    }

    // Process payment and update wallet
    public String processPayment(String reference, Long walletId) {
        try {
            // Verify the payment with Interswitch
            HttpClient httpClient = HttpClientBuilder.create().build();
            HttpPost post = new HttpPost(paymentUrl + "verify");

            String timestamp = new SimpleDateFormat("yyyyMMddHHmmss").format(new Date());
            String nonce = UUID.randomUUID().toString();
            String signature = generateSignature(reference, timestamp, nonce);

            List<NameValuePair> params = new ArrayList<>();
            params.add(new BasicNameValuePair("client_id", clientId));
            params.add(new BasicNameValuePair("reference", reference));
            params.add(new BasicNameValuePair("timestamp", timestamp));
            params.add(new BasicNameValuePair("nonce", nonce));
            params.add(new BasicNameValuePair("signature", signature));

            post.setEntity(new UrlEncodedFormEntity(params, CHARSET));

            HttpResponse response = httpClient.execute(post);
            ObjectMapper mapper = new ObjectMapper();
            JsonNode responseNode = mapper.readTree(response.getEntity().getContent());

            // Check if payment was successful
            if (responseNode.has("response_code") && "00".equals(responseNode.get("response_code").asText())) {
                // Get the wallet
                Wallet wallet = walletService.findById(walletId);
                if (wallet != null) {
                    // Extract the amount from the verification response
                    BigDecimal amount = new BigDecimal(responseNode.get("amount").asText()).divide(new BigDecimal("100")); // Convert from kobo to naira
                    
                    // Credit the wallet
                    Wallet updatedWallet = walletService.creditWallet(walletId, amount);
                    
                    // Create transaction record
                    Transaction transaction = new Transaction(TransactionType.PAYMENT, amount, "Interswitch Payment", updatedWallet);
                    transaction.setReferenceNumber(reference);
                    transaction.setStatus("COMPLETED");
                    transactionService.save(transaction);
                    
                    return "Payment successful. Amount: " + amount + " added to wallet. New balance: " + updatedWallet.getBalance();
                }
            } else {
                // Update transaction record as failed
                Wallet wallet = walletService.findById(walletId);
                if (wallet != null) {
                    Transaction transaction = new Transaction(TransactionType.PAYMENT, new BigDecimal("0.00"), "Interswitch Payment Failed: " + responseNode.get("message").asText(), wallet);
                    transaction.setReferenceNumber(reference);
                    transaction.setStatus("FAILED");
                    transactionService.save(transaction);
                }
                return "Payment verification failed: " + responseNode.get("message").asText();
            }
        } catch (Exception e) {
            // Update transaction record as failed
            Wallet wallet = walletService.findById(walletId);
            if (wallet != null) {
                Transaction transaction = new Transaction(TransactionType.PAYMENT, new BigDecimal("0.00"), "Interswitch Payment Error: " + e.getMessage(), wallet);
                transaction.setReferenceNumber(reference);
                transaction.setStatus("FAILED");
                transactionService.save(transaction);
            }
            return "Error processing payment: " + e.getMessage();
        }
        return "Payment processing failed";
    }

    // Generate HMAC signature for API calls
    private String generateSignature(String... params) throws NoSuchAlgorithmException, InvalidKeyException {
        StringBuilder dataToSign = new StringBuilder();
        for (String param : params) {
            dataToSign.append(param);
        }
        dataToSign.append(clientSecret);

        Mac mac = Mac.getInstance(HMAC_SHA512);
        SecretKeySpec secretKeySpec = new SecretKeySpec(clientSecret.getBytes(), HMAC_SHA512);
        mac.init(secretKeySpec);

        byte[] digest = mac.doFinal(dataToSign.toString().getBytes());
        StringBuilder result = new StringBuilder();
        for (byte b : digest) {
            result.append(String.format("%02x", b));
        }
        return result.toString();
    }
}