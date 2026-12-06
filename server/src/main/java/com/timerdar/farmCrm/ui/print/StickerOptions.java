package com.timerdar.farmCrm.ui.print;

import java.time.LocalDate;

public record StickerOptions(boolean withPrice, boolean withWeight, boolean withDate,LocalDate date) {
}
