package org.deadcode.wmelite.billing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesResponseListener;
import com.android.billingclient.api.PurchasesUpdatedListener;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.List;

public class BillingForwardPurchaseStatusListener implements PurchasesResponseListener, PurchasesUpdatedListener {

    private final WMELiteFunctions wmeLiteFuncs;

    public BillingForwardPurchaseStatusListener(WMELiteFunctions wmeLiteFuncs) {
        this.wmeLiteFuncs = wmeLiteFuncs;
    }

    @Override
    public void onQueryPurchasesResponse(@NonNull BillingResult billingResult, @NonNull List<Purchase> list) {
        handlePurchaseStatusUpdate(true, billingResult, list);
    }

    @Override
    public void onPurchasesUpdated(@NonNull BillingResult billingResult, @Nullable List<Purchase> list) {
        handlePurchaseStatusUpdate(false, billingResult, list);
    }

    private void handlePurchaseStatusUpdate(boolean isRestore, @NonNull BillingResult billingResult, @Nullable List<Purchase> list)
    {
        // clear all previous transactions
        wmeLiteFuncs.IAPReceiveTransactionsStartCallback();

        int restoreError;

        System.out.println("handlePurchaseStatusUpdate: billing result response code=" + billingResult.getResponseCode());
        System.out.println("handlePurchaseStatusUpdate: billing result debug message=" + billingResult.getDebugMessage());

        restoreError = billingResult.getResponseCode();

        if (list != null) {
            for (Purchase p : list) {
                System.out.println("onPurchasesUpdated: Token=" + p.getPurchaseToken());
                String state = WMELiteFunctions.IAP_RESULT_FAILED;
                switch (p.getPurchaseState()) {
                    case Purchase.PurchaseState.PURCHASED:
                        System.out.println("onPurchasesUpdated: Purchase state=PURCHASED");
                        state = (isRestore == true) ? WMELiteFunctions.IAP_RESULT_RESTORED : WMELiteFunctions.IAP_RESULT_PURCHASED;
                        break;
                    case Purchase.PurchaseState.PENDING:
                        System.out.println("onPurchasesUpdated: Purchase state=PENDING");
                        state = WMELiteFunctions.IAP_RESULT_PENDING;
                        break;
                    default:
                        System.out.println("onPurchasesUpdated: Purchase state=STRANGE");
                        break;
                }

                for (String oneSku : p.getSkus()) {
                    wmeLiteFuncs.IAPAddTransactionCallback("trans_" + oneSku, oneSku, state);
                }
            }
        }
        else
        {
            // callback did not include any SKU info at all
            wmeLiteFuncs.IAPAddTransactionCallback(WMELiteFunctions.TRANSACTION_HEADER + WMELiteFunctions.TRANSACTION_EMPTY,
                    WMELiteFunctions.TRANSACTION_EMPTY,
                    WMELiteFunctions.IAP_RESULT_FAILED);
        }

        // engine will be informed about new transactions having arrived
        wmeLiteFuncs.IAPReceiveTransactionsEndCallback();

        if (isRestore == true) {
            // additional information to engine that restoration of previous purchases has finished
            wmeLiteFuncs.IAPRestoreFinishedCallback(restoreError);
        }
    }
}
