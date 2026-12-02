package dev.blockhider.gui;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ConfirmScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.CommonComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import dev.blockhider.storage.HiddenBlockStore;
import dev.blockhider.storage.HiddenBlockStore.Entry;

/**
 * Verwaltungs-GUI: Liste aller versteckten Bloecke dieser Welt/dieses Servers
 * mit Suche, "Einblenden" pro Eintrag und "Alle zuruecksetzen".
 */
public class HiddenBlocksScreen extends Screen {
	private static final int LIST_TOP = 58;
	private static final int ROW_HEIGHT = 22;
	private static final int WHITE = 0xFFFFFFFF;
	private static final int GRAY = 0xFFAAAAAA;

	private final @Nullable Screen parent;

	private EditBox searchBox;
	private Button prevButton;
	private Button nextButton;
	private Button resetAllButton;
	private final List<Button> showButtons = new ArrayList<>();

	private List<Entry> filtered = List.of();
	private List<Entry> pageEntries = List.of();
	private int totalCount = 0;
	private int rowsPerPage = 1;
	private int page = 0;
	private int pageCount = 1;

	public HiddenBlocksScreen(@Nullable Screen parent) {
		super(Component.translatable("blockhider.screen.title"));
		this.parent = parent;
	}

	@Override
	protected void init() {
		int cx = this.width / 2;
		this.showButtons.clear();
		this.rowsPerPage = Math.max(1, (this.height - LIST_TOP - 62) / ROW_HEIGHT);

		this.searchBox = new EditBox(this.font, cx - 150, 28, 300, 20, Component.translatable("blockhider.screen.search"));
		this.searchBox.setResponder(text -> {
			this.page = 0;
			this.refresh();
		});
		this.addRenderableWidget(this.searchBox);
		this.setInitialFocus(this.searchBox);

		for (int i = 0; i < this.rowsPerPage; i++) {
			final int row = i;
			Button button = Button.builder(Component.translatable("blockhider.screen.show"), b -> this.showRow(row))
					.pos(cx + 90, LIST_TOP + i * ROW_HEIGHT)
					.size(60, 20)
					.build();
			this.showButtons.add(button);
			this.addRenderableWidget(button);
		}

		this.prevButton = Button.builder(Component.literal("<"), b -> {
			this.page--;
			this.refresh();
		}).pos(cx - 150, this.height - 52).size(30, 20).build();
		this.nextButton = Button.builder(Component.literal(">"), b -> {
			this.page++;
			this.refresh();
		}).pos(cx + 120, this.height - 52).size(30, 20).build();
		this.addRenderableWidget(this.prevButton);
		this.addRenderableWidget(this.nextButton);

		this.resetAllButton = Button.builder(Component.translatable("blockhider.screen.reset_all"), b -> this.confirmReset())
				.pos(cx - 154, this.height - 28).size(150, 20).build();
		this.addRenderableWidget(this.resetAllButton);
		this.addRenderableWidget(Button.builder(CommonComponents.GUI_DONE, b -> this.onClose())
				.pos(cx + 4, this.height - 28).size(150, 20).build());

		this.refresh();
	}

	private void refresh() {
		List<Entry> all = HiddenBlockStore.entries();
		this.totalCount = all.size();

		String query = this.searchBox.getValue().trim().toLowerCase(Locale.ROOT);
		List<Entry> result = new ArrayList<>();
		for (Entry entry : all) {
			if (query.isEmpty() || describe(entry).toLowerCase(Locale.ROOT).contains(query)) {
				result.add(entry);
			}
		}
		this.filtered = result;

		this.pageCount = Math.max(1, (result.size() + this.rowsPerPage - 1) / this.rowsPerPage);
		this.page = Mth.clamp(this.page, 0, this.pageCount - 1);

		int from = this.page * this.rowsPerPage;
		int to = Math.min(from + this.rowsPerPage, result.size());
		this.pageEntries = result.subList(from, to);

		for (int i = 0; i < this.showButtons.size(); i++) {
			this.showButtons.get(i).visible = i < this.pageEntries.size();
		}
		this.prevButton.active = this.page > 0;
		this.nextButton.active = this.page < this.pageCount - 1;
		this.resetAllButton.active = this.totalCount > 0;
	}

	private void showRow(int row) {
		if (row < 0 || row >= this.pageEntries.size()) {
			return;
		}
		Entry entry = this.pageEntries.get(row);
		HiddenBlockStore.unhide(this.minecraft, entry.dimension(), entry.pos());
		this.refresh();
	}

	private void confirmReset() {
		this.minecraft.gui.setScreen(new ConfirmScreen(confirmed -> {
			if (confirmed) {
				HiddenBlockStore.unhideAll(this.minecraft);
			}
			this.minecraft.gui.setScreen(this);
		}, Component.translatable("blockhider.screen.confirm_title"),
				Component.translatable("blockhider.screen.confirm_text", this.totalCount)));
	}

	private static String describe(Entry entry) {
		BlockPos p = entry.pos();
		return entry.block() + "  " + p.getX() + " " + p.getY() + " " + p.getZ() + "  " + shortDimension(entry.dimension());
	}

	private static String shortDimension(String dimension) {
		int colon = dimension.indexOf(':');
		return colon >= 0 ? dimension.substring(colon + 1) : dimension;
	}

	@Override
	public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
		super.extractRenderState(graphics, mouseX, mouseY, delta);

		int cx = this.width / 2;
		graphics.centeredText(this.font, this.title, cx, 10, WHITE);

		if (this.pageEntries.isEmpty()) {
			Component empty = Component.translatable(this.totalCount == 0
					? "blockhider.screen.empty" : "blockhider.screen.no_match");
			graphics.centeredText(this.font, empty, cx, LIST_TOP + 10, GRAY);
		}

		for (int i = 0; i < this.pageEntries.size(); i++) {
			Entry entry = this.pageEntries.get(i);
			BlockPos p = entry.pos();
			int y = LIST_TOP + i * ROW_HEIGHT + 6;
			Component line = Component.literal(entry.block() + "   " + p.getX() + ", " + p.getY() + ", " + p.getZ());
			Component dim = Component.literal(shortDimension(entry.dimension()));
			graphics.text(this.font, line.getVisualOrderText(), cx - 150, y, WHITE, true);
			graphics.text(this.font, dim.getVisualOrderText(), cx + 90 - 6 - this.font.width(dim), y, GRAY, true);
		}

		Component pageText = Component.translatable("blockhider.screen.page", this.page + 1, this.pageCount);
		graphics.centeredText(this.font, pageText, cx, this.height - 46, GRAY);
	}

	@Override
	public void onClose() {
		this.minecraft.gui.setScreen(this.parent);
	}
}
