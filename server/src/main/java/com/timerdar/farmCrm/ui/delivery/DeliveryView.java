package com.timerdar.farmCrm.ui.delivery;

import com.timerdar.farmCrm.dto.DeliveryOrderNumForConsumer;
import com.timerdar.farmCrm.dto.DeliveryStop;
import com.timerdar.farmCrm.dto.DeliverySummaryItem;
import com.timerdar.farmCrm.service.ConsumerService;
import com.timerdar.farmCrm.service.OrderService;
import com.timerdar.farmCrm.ui.MainView;
import com.timerdar.farmCrm.ui.components.ConsumerWithOrdersComponent;
import com.timerdar.farmCrm.ui.print.BillPrintStore;
import com.vaadin.flow.component.Component;
import com.vaadin.flow.component.Text;
import com.vaadin.flow.component.UI;
import com.vaadin.flow.component.button.Button;
import com.vaadin.flow.component.button.ButtonVariant;
import com.vaadin.flow.component.confirmdialog.ConfirmDialog;
import com.vaadin.flow.component.details.Details;
import com.vaadin.flow.component.dialog.Dialog;
import com.vaadin.flow.component.notification.Notification;
import com.vaadin.flow.component.grid.Grid;
import com.vaadin.flow.component.grid.dataview.GridListDataView;
import com.vaadin.flow.component.grid.dnd.GridDropLocation;
import com.vaadin.flow.component.grid.dnd.GridDropMode;
import com.vaadin.flow.component.html.Div;
import com.vaadin.flow.component.icon.Icon;
import com.vaadin.flow.component.icon.VaadinIcon;
import com.vaadin.flow.component.orderedlayout.HorizontalLayout;
import com.vaadin.flow.component.orderedlayout.Scroller;
import com.vaadin.flow.component.orderedlayout.VerticalLayout;
import com.vaadin.flow.component.textfield.TextArea;
import com.vaadin.flow.component.textfield.TextField;
import com.vaadin.flow.data.value.ValueChangeMode;
import com.vaadin.flow.router.Route;
import com.vaadin.flow.server.VaadinServletRequest;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

@Route(value = "delivery", layout = MainView.class)
public class DeliveryView extends VerticalLayout {

	private Component search;
	private final VerticalLayout stops = new VerticalLayout();
	private final Dialog summaryDialog = new Dialog();
	private final Dialog reorderDialog = new Dialog("Изменение порядка доставки");
	private final Dialog copyDialog = new Dialog();

	private final OrderService orderService;
	private final ConsumerService consumerService;
	private final BillPrintStore billPrintStore;

	private DeliveryStop draggedItem;

	@Autowired
	public DeliveryView(OrderService orderService, ConsumerService consumerService, BillPrintStore billPrintStore){
		this.orderService = orderService;
		this.consumerService = consumerService;
		this.billPrintStore = billPrintStore;

		setAlignItems(Alignment.CENTER);
		setSpacing(false);

		search = getSearchBox();
		stops.setPadding(false);
		stops.setSpacing(false);
		stops.setWidthFull();
		Scroller scroller = new Scroller(stops);
		scroller.setSizeFull();
		Button copy = getBillCopyButton();
		Button b = getSummaryButton();
		Button clean = getCleanButton();
		Button reorder = getReorderConsumersButton();
		setHeightFull();

		refreshGrid();
		add(search, summaryDialog, copy, b, clean, reorder, scroller);
		setFlexGrow(1, scroller);
	}

	private void refreshGrid() {
		stops.removeAll();
		List<DeliveryStop> data = orderService.getDeliveryStops();
		if (data.isEmpty()) {
			stops.add(new Div("Записи не найдены :("));
			return;
		}
		for (DeliveryStop stop : data) {
			stops.add(new ConsumerWithOrdersComponent(stop, orderService));
		}
	}

	public void filterGrid(String filter) {
		String needle = filter == null ? "" : filter.toLowerCase();
		stops.getChildren().forEach(component -> {
			if (component instanceof ConsumerWithOrdersComponent row) {
				row.setVisible(row.getConsumerName().toLowerCase().contains(needle));
			}
		});
	}

	private Button getBillCopyButton(){
		Button button = new Button("Скопировать чеки доставки");
		button.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		button.setWidthFull();

		button.addClickListener(e -> {
			renderBillCopyDialog();
			copyDialog.open();
		});

		return button;
	}

	private void renderBillCopyDialog() {
		copyDialog.removeAll();
		VerticalLayout layout = new VerticalLayout();
		layout.add(new Div("Для копирования нажмите на текст (он сам выделится) и скопируйте его"));
		TextArea textArea = new TextArea("Чеки доставки");
		textArea.setValue(orderService.getBills());
		textArea.setWidthFull();
		textArea.setHeight("300px");
		textArea.setReadOnly(true);

		layout.addClickListener(e ->
				UI.getCurrent().getPage().executeJs(
						"var textarea = document.querySelector('vaadin-text-area textarea');" +
								"textarea.select();"
				)
		);

		Button print = new Button(new Icon(VaadinIcon.PRINT), e -> openBillPrint(textArea.getValue()));
		print.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		print.setAriaLabel("Печать");
		print.setTooltipText("Печать");

		Button close = new Button(new Icon(VaadinIcon.CLOSE), e -> copyDialog.close());
		close.setAriaLabel("Закрыть");

		HorizontalLayout actions = new HorizontalLayout(print, close);
		actions.setPadding(false);
		actions.setSpacing(true);
		actions.setAlignItems(Alignment.CENTER);

		layout.add(textArea);
		copyDialog.add(layout, actions);
	}

	private void openBillPrint(String text) {
		if (text == null || text.isBlank()) {
			Notification.show("Нет текста для печати");
			return;
		}
		String token = billPrintStore.put(text);
		String context = VaadinServletRequest.getCurrent().getContextPath();
		UI.getCurrent().getPage().open(context + "/bills/print/" + token, "_blank");
	}

	private Button getSummaryButton(){
		Button button = new Button("Сводка по продукции");
		button.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		button.setWidthFull();
		button.addClickListener(e -> {
			renderSummaryDialog();
			summaryDialog.open();
		});
		return button;
	}

	private void renderSummaryDialog(){
		summaryDialog.setHeaderTitle("Сводка по заказанным продукциям");
		summaryDialog.getFooter().removeAll();
		summaryDialog.removeAll();

		VerticalLayout layout = new VerticalLayout();
		layout.add(new Text("Ниже представлены позиции и количество заказанных/изготовленных"));


		for(DeliverySummaryItem item : orderService.getDeliverySummary()){
			Details details = new Details(item.getProductName() + " " + item.getOrderedCount() + "/" + item.getCreatedCount());
			for(String consumerName : item.getConsumers().keySet())
				details.add(new Div(consumerName + " " + item.getConsumers().get(consumerName) + " шт."));
			layout.add(new Div(details));
		}

		summaryDialog.add(layout);

		summaryDialog.getFooter().add(new Button("Закрыть", e -> summaryDialog.close()));
	}

	private Button getCleanButton(){
		ConfirmDialog confirm = new ConfirmDialog();
		confirm.setHeader("Внимание!");
		confirm.setText("Вы уверены, что хотите выполнить очистку всех заказов в доставке? Все заказы перенесутся в архив");
		confirm.setCancelable(true);
		confirm.setCancelText("Отмена");
		confirm.setConfirmText("Очистить");
		confirm.setConfirmButtonTheme("error");
		confirm.addConfirmListener(e -> {
				orderService.clearDelivery();
				refreshGrid();
		});

		Button button = new Button("Очистить доставку");
		button.addThemeVariants(ButtonVariant.LUMO_ERROR);
		button.addClickListener(e -> confirm.open());
		button.setWidthFull();

		return button;
	}

	private Button getReorderConsumersButton(){
		Button button = new Button("Поменять порядок доставки");
		button.addThemeVariants(ButtonVariant.LUMO_PRIMARY);
		button.setWidthFull();

		button.addClickListener(e -> {
			renderReorderDialog();
			reorderDialog.open();
		});

		return button;
	}

	private void renderReorderDialog() {
		reorderDialog.removeAll();
		reorderDialog.getFooter().removeAll();
		reorderDialog.getElement().getClassList().add("custom-dialog-class");

		VerticalLayout dialogLayout = new VerticalLayout();
		dialogLayout.add(new Div("Для изменения порядка зажмите строчку с заказчиком и перенесите в нужное место"));

		List<DeliveryStop> data = orderService.getDeliveryStops();
		Grid<DeliveryStop> reorderGrid = new Grid<>();
		GridListDataView<DeliveryStop> dataView = reorderGrid.setItems(data);
		reorderGrid.setRowsDraggable(true);
		reorderGrid.addColumn(this::getReorderGridItem);

		reorderGrid.addDragStartListener(e -> {
			draggedItem = e.getDraggedItems().get(0);
			reorderGrid.setDropMode(GridDropMode.BETWEEN);
		});

		reorderGrid.addDropListener(e -> {
			DeliveryStop targetConsumer = e.getDropTargetItem().orElse(null);
			GridDropLocation dropLocation = e.getDropLocation();

			boolean droppedOntoItself = draggedItem.equals(targetConsumer);

			if(targetConsumer == null || droppedOntoItself) return;

			dataView.removeItem(draggedItem);

			if(dropLocation == GridDropLocation.BELOW){
				dataView.addItemAfter(draggedItem, targetConsumer);
			}else{
				dataView.addItemBefore(draggedItem, targetConsumer);
			}
		});

		reorderGrid.addDragEndListener(e -> {
			draggedItem = null;
			reorderGrid.setDropMode(null);
		});

		dialogLayout.add(reorderGrid);

		reorderDialog.add(dialogLayout);

		Button close = new Button("Отмена", e ->
				reorderDialog.close()
		);
		close.addThemeVariants(ButtonVariant.LUMO_ERROR);

		Button accept = new Button("Сохранить", e -> {
			List<DeliveryOrderNumForConsumer> resultOrder = new ArrayList<>();
			List<DeliveryStop> items = dataView.getItems().toList();
			for (int i = 0; i < items.size(); i++){
				resultOrder.add(new DeliveryOrderNumForConsumer((int) items.get(i).id(), i));
			}
			consumerService.setDeliveryConsumersOrder(resultOrder);
			refreshGrid();
			reorderDialog.close();
		});
		accept.addThemeVariants(ButtonVariant.LUMO_SUCCESS);
		reorderDialog.getFooter().add(close, accept);
	}
	private String getReorderGridItem(DeliveryStop stop){
		return stop.name() + " " + stop.address();
	}

	public HorizontalLayout getSearchBox(){
		HorizontalLayout search = new HorizontalLayout();

		TextField searchField = new TextField();
		searchField.setPlaceholder("Введите имя");
		searchField.setWidthFull();
		searchField.setValueChangeMode(ValueChangeMode.LAZY);
		searchField.addValueChangeListener(e ->
				filterGrid(e.getValue()));

		search.add(new Icon(VaadinIcon.SEARCH));
		search.add(searchField);
		search.setWidthFull();
		search.setAlignItems(Alignment.CENTER);

		return search;
	}
}
