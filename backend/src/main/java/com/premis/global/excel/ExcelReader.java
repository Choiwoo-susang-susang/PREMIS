package com.premis.global.excel;

/*
 * 1230_이관용_업로드된 엑셀 파일을 읽는 기능 구현
 */

import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.springframework.stereotype.Component;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.CellType;
import org.apache.poi.ss.usermodel.DataFormatter;
import org.apache.poi.ss.usermodel.DateUtil;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.ooxml.POIXMLException;
import org.apache.poi.openxml4j.exceptions.OpenXML4JRuntimeException;
import org.apache.poi.util.RecordFormatException;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.xssf.usermodel.XSSFWorkbookType;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.math.BigDecimal;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.Locale;


@Component
public class ExcelReader {

    public ExcelFile read(String fileName, byte[] content) {
        if (fileName == null || !fileName.toLowerCase(Locale.ROOT).endsWith(".xlsx")
                || content == null || content.length == 0) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }

        try (XSSFWorkbook workbook = new XSSFWorkbook(new ByteArrayInputStream(content))) {
            if (workbook.getNumberOfSheets() == 0
                    || !XSSFWorkbookType.XLSX.getContentType().equals(workbook.getPackagePart().getContentType())) {
                throw new BusinessException(ErrorCode.INVALID_INPUT);
            }

            DataFormatter formatter = new DataFormatter(Locale.KOREA);
            formatter.setUseCachedValuesForFormulaCells(true);

            List<ExcelSheet> sheets = new ArrayList<>();

            for (Sheet sheet : workbook) {
                sheets.add(readSheet(sheet, formatter));
            }

            return new ExcelFile(fileHash(content), sheets);
        } catch (IOException | POIXMLException | OpenXML4JRuntimeException | RecordFormatException
                 | IllegalArgumentException | IllegalStateException e) {
            throw new BusinessException(ErrorCode.INVALID_INPUT);
        }
    }


    private ExcelSheet readSheet(Sheet sheet, DataFormatter formatter) {
        List<ExcelRow> rows = new ArrayList<>();

        for (Row row : sheet) {
            ExcelRow result = readRow(row, formatter);

            if (!result.values().isEmpty() || !result.errors().isEmpty()) {
                rows.add(result);
            }
        }

        return new ExcelSheet(sheet.getSheetName(), rows);
    }

    private ExcelRow readRow(Row row, DataFormatter formatter) {
        Map<Integer, String> values = new LinkedHashMap<>();
        Map<Integer, String> errors = new LinkedHashMap<>();

        for (Cell cell : row) {
            int columnNo = cell.getColumnIndex() + 1;
            CellType type = cell.getCellType();

            if (type == CellType.FORMULA) {
                type = cell.getCachedFormulaResultType();
                String cached = ((XSSFCell) cell).getRawValue();

                if (cached == null || (type == CellType.NUMERIC && cached.isBlank())) {
                    errors.put(columnNo, "수식 계산 결과가 없습니다.");
                    continue;
                }
            }

            if (type == CellType.ERROR) {
                errors.put(columnNo, "엑셀 셀에 오류가 있습니다.");
                continue;
            }

            String value = readValue(cell, type, formatter);

            if (!value.isBlank()) {
                values.put(columnNo, value);
            }
        }

        return new ExcelRow(row.getRowNum() + 1, values, errors);
    }

    private String readValue(Cell cell, CellType type, DataFormatter formatter) {
        if (type == CellType.NUMERIC && !DateUtil.isCellDateFormatted(cell)) {
            String format = cell.getCellStyle().getDataFormatString();
            if (format == null || !format.matches("0{2,}")) {
                return BigDecimal.valueOf(cell.getNumericCellValue()).stripTrailingZeros().toPlainString();
            }
        }
        return formatter.formatCellValue(cell);
    }

    private String fileHash(byte[] content) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(content);
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new BusinessException(ErrorCode.INTERNAL_ERROR);
        }
    }
}
