package org.deadcode.wmelite.billing;

import android.app.Activity;
import android.content.Context;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.AcknowledgePurchaseParams;
import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingClientStateListener;
import com.android.billingclient.api.BillingFlowParams;
import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesResponseListener;
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsParams;
import com.android.billingclient.api.SkuDetailsResponseListener;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.ArrayList;
import java.util.List;

public class WMELiteBillingImpl implements PurchasesUpdatedListener {

    private final WMELiteFunctions wmeliteFuncs;

    private final BillingImplWorkerThread biThread;

    public WMELiteBillingImpl(WMELiteFunctions wmeliteFuncs)
    {
        this.wmeliteFuncs = wmeliteFuncs;
        biThread = new BillingImplWorkerThread(this);
    }

    public void initialize(Context c) {
        biThread.startThread(c);
    }

    public void dispose() {
        biThread.stopThread();
    }

    public void refresh() {
        biThread.doRefresh();
    }

    // get SKU details and have listener perform all wmelite engine callbacks
    public void verifyProducts(ArrayList<String> skuList, SkuDetailsResponseListener listener) {
        biThread.doSkuDetails(skuList, listener);
    }

    // get SKU details (again) and let listener check & initiate the actual purchase
    public void startPurchase(ArrayList<String> skuList, SkuDetailsResponseListener listener) {
        biThread.doSkuDetails(skuList, listener);
    }

    // now actually purchase the SKU
    public void continuePurchase(Activity act, SkuDetails details) {
        biThread.doPurchase(act, details);
    }

    // callback to handle the purchase result
    @Override
    public void onPurchasesUpdated(
            @NonNull BillingResult billingResult, @Nullable List<Purchase> purchases) {
        wmeliteFuncs.iapPurchaseEvaluate(billingResult, purchases);
    }

    // get existing purchases and have listener check whether to actually acknowledge
    public void startAcknowledge(PurchasesResponseListener listener) {
        biThread.doQueryPurchases(listener);
    }

    // execute the actual acknowledge here
    public void executeAcknowledge(Purchase p, AcknowledgePurchaseResponseListener listener) {
        biThread.doAcknowledge(p, listener);
    }
}
