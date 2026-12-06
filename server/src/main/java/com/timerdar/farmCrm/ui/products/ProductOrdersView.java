package com.timerdar.farmCrm.ui.products;

import com.timerdar.farmCrm.dto.CreateOrderRequest;
import com.timerdar.farmCrm.dto.OrderWithNameAndWeightable;
import com.timerdar.farmCrm.dto.ProductChangeRequest;
import com.timerdar.farmCrm.dto.ProductWithOrdersCount;
import com.timerdar.farmCrm.model.Consumer;
import com.timerdar.farmCrm.model.OrderStatus;
import com.timerdar.farmCrm.model.Product;
import com.timerdar.farmCrm.service.ConsumerService;
import com.timerdar.farmCrm.service.OrderService;
import com.timerdar.farmCrm.service.ProductService;
import com.timerdar.farmCrm.ui.OrdersListView;
import com.timerdar.farmCrm.ui.print.StickerPrintDialog;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.combobox.ComboBox;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.formlayout.FormLayout;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.IntegerField;
import com.vaadin.flow.component.textfield.NumberField;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.router.Route;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.List;

@Route("products/:id/orders")
public class ProductOrdersView extends OrdersListView {

	private final ProductService productService;
	private final ConsumerService consumerService;
	private final StickerPrintDialog stickerPrintDialog;

	@Autowired
	public ProductOrdersView(OrderService orderService, ProductService productService, ConsumerService consumerService,
							 StickerPrintDialog stickerPrintDialog){
		super(orderService);
		this.productService = productService;
		this.consumerService = consumerService;
		this.stickerPrintDialog = stickerPrintDialog;
	}

	@Override
	public List<OrderWithNameAndWeightable> getData() {
		return orderService.getOrdersWithName(getEntityId(), "products", OrderStatus.CREATED.toString());
	}

	@Override
	public Component getEditableEntity(Long id) {
		ProductWithOrdersCount product = productService.getProductById(id);
		FormLayout card = new FormLayout();

		TextField name = new TextField("Название");
		name.setValue(product.getName());
		name.setReadOnly(true);
		name.setWidthFull();

		NumberField cost = new NumberField("Цена");
		cost.setValue((double) product.getCost());
		cost.setReadOnly(true);
		cost.setWidthFull();

		NumberField createdCount = new NumberField("Изготовлено");
		createdCount.setValue((double) product.getCreatedCount());
		createdCount.setReadOnly(true);
		createdCount.setStep(1);
		createdCount.setWidthFull();

		NumberField orderedCount = new NumberField("Заказано");
		orderedCount.setValue((double) product.getOrderedCount());
		orderedCount.setReadOnly(true);
		orderedCount.setWidthFull();

		Div buttons = new Div();

		Button edit = new Button(new Icon(VaadinIcon.EDIT), e -> {
			name.setReadOnly(false);
			cost.setReadOnly(false);
			createdCount.setReadOnly(false);
			buttons.setVisible(true);
			e.getSource().setVisible(false);
		});

		Button saveData = new Button(new Icon(VaadinIcon.CHECK), e -> {
			productService.updateProduct(new ProductChangeRequest(id, name.getValue(), cost.getValue(), (int) Math.round(createdCount.getValue())));
			name.setReadOnly(true);
			cost.setReadOnly(true);
			createdCount.setReadOnly(true);
			buttons.setVisible(false);
			edit.setVisible(true);
		});

		Button cancelData = new Button(new Icon(VaadinIcon.CLOSE), e -> {
			name.setReadOnly(true);
			cost.setReadOnly(true);
			createdCount.setReadOnly(true);
			buttons.setVisible(false);
			edit.setVisible(true);
		});

		Button delete = new Button(new Icon(VaadinIcon.TRASH));
		delete.addThemeVariants(ButtonVariant.LUMO_ERROR);

		ConfirmDialog dialog = new ConfirmDialog();
		dialog.setHeader("Внимание!");
		dialog.setText("Вы уверены, что хотите удалить продукт: " + product.getName());
		dialog.setCancelable(true);
		dialog.setCancelText("Отмена");
		dialog.setConfirmText("Удалить");
		dialog.setConfirmButtonTheme("error");
		dialog.addConfirmListener(e -> {
			orderService.deleteByProductId(product.getId());
			getUI().ifPresent(ui -> ui.navigate(ProductsView.class));
		});
		delete.addClickListener(e -> dialog.open());

		Button printSticker = new Button(new Icon(VaadinIcon.PRINT), e -> {
			if (name.getValue() == null || name.getValue().isBlank()) {
				Notification.show("Укажите название");
				return;
			}
			double manufacturedValue = createdCount.getValue() == null ? product.getCreatedCount() : createdCount.getValue();
			int manufactured = (int) Math.round(manufacturedValue);
			int suggestedCopies = manufactured > 0 ? manufactured : Math.max(product.getOrderedCount(), 1);
			double costValue = cost.getValue() == null ? product.getCost() : cost.getValue();
			Product snapshot = new Product(
					product.getId(),
					name.getValue().trim(),
					(int) Math.round(costValue),
					product.isWeighed(),
					manufactured
			);
			stickerPrintDialog.open(snapshot, suggestedCopies);
		});
		printSticker.addThemeVariants(ButtonVariant.LUMO_PRIMARY);

		buttons.add(saveData, cancelData);
		buttons.setVisible(false);

		card.add(name, 3);
		card.add(cost, createdCount, orderedCount);
		card.setRowSpacing("30px");
		card.add(buttons, edit, printSticker, delete);

		card.setResponsiveSteps(
				new FormLayout.ResponsiveStep("0", 1),
				new FormLayout.ResponsiveStep("250px", 3)
		);

		return card;
	}

	@Override
	public Dialog getCreateOrderDialog() {
		Product product = productService.getProductById(getEntityId());
		Dialog dialog = new Dialog();

		dialog.setHeaderTitle("Создание заказа");

		VerticalLayout layout = new VerticalLayout();
		layout.setPadding(false);

		ComboBox<Consumer> consumerChooser = new ComboBox<>();
		consumerChooser.setRequired(true);
		consumerChooser.setItemLabelGenerator(Consumer::getName);
		consumerChooser.setItems(consumerService.getAllConsumers());
		consumerChooser.setLabel("Заказчик");
		consumerChooser.setWidthFull();

		NumberField count = new NumberField("Количество");
		count.setMin(0);
		count.setRequired(true);
		count.setPlaceholder("ШТ:");
		count.setWidthFull();

		layout.add("Создание заказа для продукта " + product.getName());
		layout.add(consumerChooser, count);

		dialog.add(layout);

		Button cancelButton = new Button("Закрыть");
		cancelButton.addThemeVariants(ButtonVariant.LUMO_ERROR);
		cancelButton.addClickListener(e -> dialog.close());

		Button saveButton = new Button("Создать");
		saveButton.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
		saveButton.addClickListener(e -> {
			if(consumerChooser.isEmpty() || count.isEmpty()){
				Notification.show("Заполните все поля");
			}else{
				CreateOrderRequest req = new CreateOrderRequest(product.getId(), consumerChooser.getValue().getId(), count.getValue());
				orderService.createOrder(req);
				dialog.close();
				consumerChooser.clear();
				count.clear();
				refreshGrid();
			}
		});

		dialog.getFooter().add(cancelButton, saveButton);

		return dialog;
	}

}
