package org.deadcode.wmelite.billing;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.billingclient.api.BillingResult;
import com.android.billingclient.api.SkuDetails;
import com.android.billingclient.api.SkuDetailsResponseListener;

import org.deadcode.wmelite.WMELiteFunctions;

import java.util.ArrayList;
import java.util.List;

public class BillingVerifyProductsListener implements SkuDetailsResponseListener {

    private final WMELiteFunctions wmeLiteFuncs;

    private final ArrayList<String> skuList;

    public BillingVerifyProductsListener(WMELiteFunctions wmeLiteFuncs, ArrayList<String> skuList)
    {
        this.wmeLiteFuncs = wmeLiteFuncs;
        this.skuList = skuList;
    }

    @Override
    public void onSkuDetailsResponse(@NonNull BillingResult billingResult, @Nullable List<SkuDetails> list) {

        // START callback deletes all previous valid/invalid products
        wmeLiteFuncs.IAPReceiveProductsStartCallback();

        System.out.println("BillingVerifyProductsListener: billing result response code=" + billingResult.getResponseCode());
        System.out.println("BillingVerifyProductsListener: billing result debug message=" + billingResult.getDebugMessage());

        // check the provided list against the list of queried products, remove found items (valid products)
        if (list != null) {
            for (SkuDetails details : list) {
                wmeLiteFuncs.IAPAddValidProductCallback(details.getSku(), details.getTitle(), details.getDescription(), details.getPrice());
                skuList.remove(details.getSku());
            }
        }

        // every product left in the query-list does not exist (invalid product)
        for (String invalidProductId : skuList) {
            wmeLiteFuncs.IAPAddInvalidProductCallback(invalidProductId);
        }

        // END callback generates "ProductsValidated" event in engine
        wmeLiteFuncs.IAPReceiveProductsEndCallback();
    }
}
