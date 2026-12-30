package emu.grasscutter.data.excels;

import com.google.gson.annotations.SerializedName;
import emu.grasscutter.data.*;
import emu.grasscutter.data.common.ItemParamData;
import emu.grasscutter.game.shop.ShopInfo;
import java.util.List;

@ResourceType(name = "ShopGoodsExcelConfigData.json")
public class ShopGoodsData extends GameResource {
    private int goodsId;
    private int shopType;
    private int itemId;

    private int itemCount;

    private int costScoin;
    private int costHcoin;
    private int costMcoin;

    private List<ItemParamData> costItems;
    private int minPlayerLevel;
    private int maxPlayerLevel;

    /** What has to be done first, as text; what it means depends on the shop. */
    private List<String> preconditionParamList;

    private int buyLimit;

    @SerializedName(
            value = "subTabId",
            alternate = {"secondarySheetId"})
    private int subTabId;

    private String refreshType;
    private transient ShopInfo.ShopRefreshType refreshTypeEnum;

    private int refreshParam;

    /** Miliastra goods: the price, in the obfuscated 7.2 column. */
    @SerializedName("GJFKJNDOKBP")
    private int miliastraPrice;

    /** Miliastra goods: USE_BYD_MCOIN when paid with the top-up currency. */
    @SerializedName("KACIKPGMJPB")
    private String miliastraCostType;

    public int getMiliastraPrice() {
        return miliastraPrice;
    }

    public String getMiliastraCostType() {
        return miliastraCostType;
    }

    @Override
    public void onLoad() {
        // Most rows ship no costItems at all, and ShopInfo streams this straight from the
        // constructor - one null would throw out of loadShop's forEach and cost every
        // remaining shop, not just this row.
        if (this.costItems == null) this.costItems = List.of();

        if (this.refreshType == null) this.refreshTypeEnum = ShopInfo.ShopRefreshType.NONE;
        else {
            this.refreshTypeEnum =
                    switch (this.refreshType) {
                        case "SHOP_REFRESH_DAILY" -> ShopInfo.ShopRefreshType.SHOP_REFRESH_DAILY;
                        case "SHOP_REFRESH_WEEKLY" -> ShopInfo.ShopRefreshType.SHOP_REFRESH_WEEKLY;
                        case "SHOP_REFRESH_MONTHLY" ->
                                ShopInfo.ShopRefreshType.SHOP_REFRESH_MONTHLY;
                        default -> ShopInfo.ShopRefreshType.NONE;
                    };
        }
    }

    /** The condition of these goods, e.g. a level or a quest step, or 0. */
    public int getPrecondition() {
        if (this.preconditionParamList == null || this.preconditionParamList.isEmpty()) return 0;
        var first = this.preconditionParamList.get(0);
        return first != null && first.matches("\\d{1,9}") ? Integer.parseInt(first) : 0;
    }

    @Override
    public int getId() {
        return getGoodsId();
    }

    public int getGoodsId() {
        return goodsId;
    }

    public int getShopType() {
        return shopType;
    }

    public int getItemId() {
        return itemId;
    }

    public int getItemCount() {
        return itemCount;
    }

    public int getCostScoin() {
        return costScoin;
    }

    public int getCostHcoin() {
        return costHcoin;
    }

    public int getCostMcoin() {
        return costMcoin;
    }

    public List<ItemParamData> getCostItems() {
        return costItems;
    }

    public int getMinPlayerLevel() {
        return minPlayerLevel;
    }

    public int getMaxPlayerLevel() {
        return maxPlayerLevel;
    }

    public int getBuyLimit() {
        return buyLimit;
    }

    public int getSubTabId() {
        return subTabId;
    }

    public ShopInfo.ShopRefreshType getRefreshType() {
        return refreshTypeEnum;
    }

    public int getRefreshParam() {
        return refreshParam;
    }
}
