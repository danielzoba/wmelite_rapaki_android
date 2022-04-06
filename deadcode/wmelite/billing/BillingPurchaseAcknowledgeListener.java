package org.deadcode.wmelite.billing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.Purchase;
import com.android.billingclient.api.PurchasesResponseListener;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsResponseListener;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.ArrayList;
import java.util.List;

public class BillingPurchaseAcknowledgeListener implements PurchasesResponseListener {

    private final WMELiteFunctions wmeLiteFuncs;

    private final String sku;

    public BillingPurchaseAcknowledgeListener(WMELiteFunctions wmeLiteFuncs, String sku)
    {
        this.wmeLiteFuncs = wmeLiteFuncs;
        this.sku = sku;
    }

    @Override
    public void onQueryPurchasesResponse(@NonNull BillingResult billingResult, @NonNull List<Purchase> list) {

        System.out.println("BillingPurchaseAcknowledgeListener: billing result response code=" + billingResult.getResponseCode());
        System.out.println("BillingPurchaseAcknowledgeListener: billing result debug message=" + billingResult.getDebugMessage());

        // check the provided list against the list of queried products, remove found items (valid products)
        if (list != null) {
            for (Purchase p : list) {

                boolean skuFound = false;

                for (String oneSku : p.getSkus()) {

                    System.out.println("Checking whether SKU " + oneSku + " in purchase is in our SKU-to-ack list!");

                    if (sku.equals(oneSku)) {
                        skuFound = true;
                        break;
                    }
                }

                if (skuFound == true) {
                    if (p.getPurchaseState() == Purchase.PurchaseState.PURCHASED) {
                        if (p.isAcknowledged() == false) {
                            System.out.println("Need to acknowledge SKU : " + sku);

                            wmeLiteFuncs.iapPurchaseAcknowledgeExecute(p);
                        } else {
                            System.out.println("SKU " + sku + " is already acknowledged!");
                        }
                    } else {
                        System.out.println("SKU " + sku + " is not fully purchased, so not acknowledging!");
                    }
                }
            }
        }
    }
}
