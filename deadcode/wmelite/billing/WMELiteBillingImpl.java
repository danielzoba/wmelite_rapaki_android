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
import com.android.billingclient.api.PurchasesUpdatedListener;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsParams;
import com.android.billingclient.api.SkuDetailsResponseListener;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.List;

public class WMELiteBillingImpl implements PurchasesUpdatedListener {

    private BillingClient billingClient;

    private final WMELiteFunctions wmeliteFuncs;

    public WMELiteBillingImpl(WMELiteFunctions wmeliteFuncs)
    {
        this.wmeliteFuncs = wmeliteFuncs;
    }

    public void initialize(Context c) {
        billingClient = BillingClient.newBuilder(c).
                enablePendingPurchases().
                setListener(this).
                build();

        billingClient.startConnection(new BillingClientStateListener() {
            @Override
            public void onBillingSetupFinished(@NonNull BillingResult billingResult) {
                // Logic from ServiceConnection.onServiceConnected should be moved here.
                // mIABService = IInAppBillingService.Stub.asInterface(service);
            }

            @Override
            public void onBillingServiceDisconnected() {
                // Logic from ServiceConnection.onServiceDisconnected should be moved here.
                // mIABService = null;
            }
        });
    }

    public void dispose() {
        if (billingClient != null) {
            billingClient.endConnection();
        }
        billingClient = null;
    }

    public Purchase.PurchasesResult updatePurchases() {
        // TODO need to assure existing connection???
        if (billingClient != null) {
            return billingClient.queryPurchases(BillingClient.SkuType.INAPP);
        }
        return new Purchase.PurchasesResult(
                BillingResult.newBuilder().setResponseCode(BillingClient.BillingResponseCode.SERVICE_DISCONNECTED).build(),
                null);
    }

    public void runAsyncSkuDetailsQuery(SkuDetailsParams params,
                                        SkuDetailsResponseListener listener) {
        if (billingClient != null) {
            billingClient.querySkuDetailsAsync(params, listener);
        }
    }

    public void runAsyncBillingFlow(Activity act, SkuDetails details) {
        if (billingClient != null) {
            BillingFlowParams purchaseParams =
                    BillingFlowParams.newBuilder()
                            .setSkuDetails(details)
                            .build();

            billingClient.launchBillingFlow(act, purchaseParams);
        }
    }

    public void runAsyncPurchaseAcknowledge(AcknowledgePurchaseParams params,
                                            AcknowledgePurchaseResponseListener listener) {
        if (billingClient != null) {
            billingClient.acknowledgePurchase(params, listener);
        }
    }

    @Override
    public void onPurchasesUpdated(
            @NonNull BillingResult billingResult, @Nullable List<Purchase> purchases) {
        wmeliteFuncs.iapPurchaseEvaluate(billingResult, purchases);
    }
}
