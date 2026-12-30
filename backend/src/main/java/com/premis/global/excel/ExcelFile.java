package com.premis.global.excel;

/*
 *1230_이관용_엑셀 파일을 전달하는 기능 구현
 */

import java.util.List;

public record ExcelFile(String fileHash, List<ExcelSheet> sheets) {
}
