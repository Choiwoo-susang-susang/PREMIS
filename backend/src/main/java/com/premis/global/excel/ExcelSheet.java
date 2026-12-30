package com.premis.global.excel;

/*
* 1230_이관용_엑셀 시트 전달하는 기능 구현
 */

import java.util.List;

public record ExcelSheet(String sheetName, List<ExcelRow> rows) {
}
