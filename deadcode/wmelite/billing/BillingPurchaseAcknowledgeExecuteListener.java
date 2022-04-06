package org.deadcode.wmelite.billing;

import androidx.annotation.NonNull;

import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
import com.android.billingclient.api.BillingResult;

public class BillingPurchaseAcknowledgeExecuteListener implements AcknowledgePurchaseResponseListener {

    public BillingPurchaseAcknowledgeExecuteListener() {

    }

    @Override
    public void onAcknowledgePurchaseResponse(@NonNull BillingResult billingResult) {
        System.out.println("BillingPurchaseAcknowledgeExecuteListener: billing result response code=" + billingResult.getResponseCode());
        System.out.println("BillingPurchaseAcknowledgeExecuteListener: billing result debug message=" + billingResult.getDebugMessage());
    }
}
