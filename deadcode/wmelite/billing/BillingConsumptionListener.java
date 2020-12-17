package org.deadcode.wmelite.billing;

import androidx.annotation.NonNull;

import com.android.billingclient.api.AcknowledgePurchaseResponseListener;
import com.android.billingclient.api.BillingClient;
import com.android.billingclient.api.BillingResult;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.ArrayList;

public class BillingConsumptionListener {

    private final boolean isRestore;

    private final WMELiteFunctions wmeliteFuncs;

    private final ArrayList<String> skusToConsume = new ArrayList<>();

    public BillingConsumptionListener(WMELiteFunctions wmeliteFuncs, boolean isRestore)
    {
        this.wmeliteFuncs = wmeliteFuncs;
        this.isRestore = isRestore;
    }

    public BillingConsumptionListenerInstance addPurchase(String sku)
    {
        skusToConsume.add(sku);
        return new BillingConsumptionListenerInstance(sku);
    }

    class BillingConsumptionListenerInstance implements AcknowledgePurchaseResponseListener
    {
        private final String sku;

        public BillingConsumptionListenerInstance(String sku) {
            this.sku = sku;
        }

        @Override
        public void onAcknowledgePurchaseResponse(@NonNull BillingResult billingResult) {
            if (billingResult.getResponseCode() != BillingClient.BillingResponseCode.OK) {
                if (isRestore) {
                    wmeliteFuncs.IAPAddTransactionCallback("trans_" + sku, sku, WMELiteFunctions.IAP_RESULT_RESTORED);
                } else {
                    wmeliteFuncs.IAPAddTransactionCallback("trans_" + sku, sku, WMELiteFunctions.IAP_RESULT_PURCHASED);
                }
            }
            else {
                wmeliteFuncs.IAPAddTransactionCallback("trans_" + sku, sku, WMELiteFunctions.IAP_RESULT_FAILED);
            }

            skusToConsume.remove(sku);

            if (skusToConsume.size() == 0) {
                wmeliteFuncs.IAPReceiveTransactionsEndCallback();

                if (isRestore) {
                    wmeliteFuncs.IAPRestoreFinishedCallback(0);
                }
            }
        }
    }
}
