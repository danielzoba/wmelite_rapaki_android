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

public class WMELiteBillingImpl {

    private final WMELiteFunctions wmeliteFuncs;
    
    private BillingImplWorkerThread biThread;

    public WMELiteBillingImpl(WMELiteFunctions wmeliteFuncs)
    {
        this.wmeliteFuncs = wmeliteFuncs;

        // cannot start a thread twice, thus need to create a new one each time the
        // activity initializes in app billing
        biThread = null;
    }

    public void initialize(Context c) {
        if (biThread != null)
        {
            // stop an old leftover instance
            biThread.stopThread();
        }

        biThread = new BillingImplWorkerThread(new BillingForwardPurchaseStatusListener(wmeliteFuncs));
        biThread.startThread(c);
    }

    public void dispose() {
        biThread.stopThread();
        biThread = null;
    }

    public void refresh() {
        // do a null-instance check as this could be called while the tread does not exist
        if (biThread != null) {
            biThread.doRefresh();
        }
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

    // get existing purchases and have listener check whether to actually acknowledge
    public void startAcknowledge(PurchasesResponseListener listener) {
        biThread.doQueryPurchases(listener);
    }

    // execute the actual acknowledge here
    public void executeAcknowledge(Purchase p, AcknowledgePurchaseResponseListener listener) {
        biThread.doAcknowledge(p, listener);
    }

    // get existing purchases and have listener report all towards wmelite engine
    public void restorePurchases(PurchasesResponseListener listener) {
        biThread.doQueryPurchases(listener);
    }
}
