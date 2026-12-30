package com.premis.global.excel;

/*
 *1230_이관용_엑셀의 행을 전달하는 기능 구현
 */

import java.util.Map;

public record ExcelRow(int rowNo, Map<Integer, String> values, Map<Integer, String> errors) {

    public String value(int columnNo) {
        return values.getOrDefault(columnNo, "");
    }
}
