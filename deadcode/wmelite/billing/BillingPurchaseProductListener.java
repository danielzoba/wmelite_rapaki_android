package org.deadcode.wmelite.billing;

import android.os.Handler;
import android.os.Message;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsResponseListener;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.ArrayList;
import java.util.List;

public class BillingPurchaseProductListener implements SkuDetailsResponseListener {

    private final WMELiteFunctions wmeLiteFuncs;

    private final String sku;

    private final Handler iabStartPurchaseHandler;

    public BillingPurchaseProductListener(WMELiteFunctions wmeLiteFuncs, String sku, Handler iabStartPurchaseHandler)
    {
        this.wmeLiteFuncs = wmeLiteFuncs;
        this.sku = sku;
        this.iabStartPurchaseHandler = iabStartPurchaseHandler;
    }

    @Override
    public void onSkuDetailsResponse(@NonNull BillingResult billingResult, @Nullable List<SkuDetails> list) {

        System.out.println("BillingPurchaseProductListener: billing result response code=" + billingResult.getResponseCode());
        System.out.println("BillingPurchaseProductListener: billing result debug message=" + billingResult.getDebugMessage());

        SkuDetails skuToPurchase = null;

        // is this the
        if (list != null) {
            for (SkuDetails details : list) {
                if (details.getSku().equals(sku))
                {
                    skuToPurchase = details;
                    break;
                }
            }
        }

        if (skuToPurchase != null)
        {
            Message msg = iabStartPurchaseHandler.obtainMessage();
            msg.obj = skuToPurchase;
            iabStartPurchaseHandler.sendMessage(msg);
        }
        else
        {
            // START callback removes previous transaction list
            wmeLiteFuncs.IAPReceiveTransactionsStartCallback();
            wmeLiteFuncs.IAPAddTransactionCallback("trans_" + sku, sku, WMELiteFunctions.IAP_RESULT_FAILED);
            wmeLiteFuncs.IAPReceiveTransactionsEndCallback();
        }
    }
}
