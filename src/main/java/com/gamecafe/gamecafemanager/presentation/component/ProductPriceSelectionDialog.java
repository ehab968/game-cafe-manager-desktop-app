package com.gamecafe.gamecafemanager.presentation.component;

import com.gamecafe.gamecafemanager.domain.model.Product;
import com.gamecafe.gamecafemanager.domain.model.ProductPriceOption;
import com.gamecafe.gamecafemanager.presentation.format.ApplicationDisplayService;
import com.gamecafe.gamecafemanager.presentation.style.UiStyles;
import java.util.Optional;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.layout.Region;
import javafx.stage.Window;

/** Explicit cashier choice; closing the dialog produces no sale. */
public final class ProductPriceSelectionDialog {
    private ProductPriceSelectionDialog() { }

    public static Optional<ProductPriceOption> show(Product product,
            ApplicationDisplayService display, Window owner) {
        Dialog<ProductPriceOption> dialog = new Dialog<>();
        UiStyles.apply(dialog.getDialogPane());
        dialog.setTitle("Select selling price");
        dialog.setHeaderText(product.getName());
        if (owner != null) {
            dialog.initOwner(owner);
        }
        ButtonType first = new ButtonType("Price 1 — "
                + display.formatMoney(product.getPrice1()), ButtonBar.ButtonData.OTHER);
        ButtonType second = new ButtonType("Price 2 — "
                + display.formatMoney(product.getPrice2()), ButtonBar.ButtonData.OTHER);
        dialog.getDialogPane().getButtonTypes().setAll(first, second, ButtonType.CANCEL);
        dialog.getDialogPane().setPrefWidth(700.0);
        Button firstButton = (Button) dialog.getDialogPane().lookupButton(first);
        Button secondButton = (Button) dialog.getDialogPane().lookupButton(second);
        firstButton.getStyleClass().add("primary-button");
        for (Button priceButton : new Button[] {firstButton, secondButton}) {
            priceButton.setWrapText(true);
            priceButton.setPrefWidth(220.0);
            priceButton.setMinWidth(Region.USE_PREF_SIZE);
            priceButton.setMinHeight(Region.USE_PREF_SIZE);
        }
        dialog.setResultConverter(button -> button == first ? ProductPriceOption.PRICE_1
                : button == second ? ProductPriceOption.PRICE_2 : null);
        return dialog.showAndWait();
    }
}
