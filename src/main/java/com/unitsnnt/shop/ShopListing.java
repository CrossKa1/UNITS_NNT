package com.unitsnnt.shop;

import net.minecraft.world.item.ItemStack;

/**
 * Позиция магазина: образец предмета (количество 1), цена за штуку и описание.
 * Товар бесконечный: покупка не расходует образец.
 */
public record ShopListing(long id, ItemStack stack, long price, String description) {

    public static final int MAX_DESCRIPTION_LENGTH = 200;
    public static final long MAX_PRICE = 1_000_000_000L;
    public static final int MAX_STACK_QUANTITY = 64;

    /**
     * Сколько штук можно купить за раз: до 64, а для нестакуемых предметов
     * (кровать, жемчуг Эндера) — максимум, который помещается в один слот.
     */
    public int maxQuantity() {
        return Math.max(1, Math.min(MAX_STACK_QUANTITY, this.stack.getMaxStackSize()));
    }
}
