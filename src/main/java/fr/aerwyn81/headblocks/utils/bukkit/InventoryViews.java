package fr.aerwyn81.headblocks.utils.bukkit;

import org.bukkit.entity.HumanEntity;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryView;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;

public final class InventoryViews {
    private static final MethodHandle GET_TOP_INVENTORY = topInventoryHandle();

    private InventoryViews() {
    }

    private static MethodHandle topInventoryHandle() {
        try {
            return MethodHandles.publicLookup().findVirtual(InventoryView.class, "getTopInventory",
                    MethodType.methodType(Inventory.class));
        } catch (ReflectiveOperationException e) {
            throw new ExceptionInInitializerError(e);
        }
    }

    public static Inventory topInventory(HumanEntity viewer) {
        Object view = viewer.getOpenInventory();
        if (view == null) {
            return null;
        }

        try {
            return (Inventory) GET_TOP_INVENTORY.invoke(view);
        } catch (RuntimeException | Error e) {
            throw e;
        } catch (Throwable e) {
            throw new IllegalStateException(e);
        }
    }
}
