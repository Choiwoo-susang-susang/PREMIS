package com.premis.global.excel;
/*
 * 1230_이관용_엑셀 파일 읽기 테스트 코드 작성
 */

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.io.ClassPathResource;
import org.junit.jupiter.api.Test;
import org.apache.poi.ss.usermodel.Row;
import org.apache.poi.ss.usermodel.Sheet;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.apache.poi.ss.usermodel.Cell;
import org.apache.poi.ss.usermodel.FormulaError;
import org.apache.poi.xssf.usermodel.XSSFCell;
import org.apache.poi.ss.usermodel.CellStyle;
import com.premis.global.exception.BusinessException;
import com.premis.global.exception.ErrorCode;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.apache.poi.xssf.usermodel.XSSFWorkbookType;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.io.ByteArrayOutputStream;
import java.time.LocalDate;


import static org.assertj.core.api.Assertions.assertThat;

class ExcelReaderTest {

    private final ExcelReader reader = new ExcelReader();


    private byte[] bytes(XSSFWorkbook workbook) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        workbook.write(output);
        return output.toByteArray();
    }

    private byte[] template(String type) throws IOException {
        return new ClassPathResource("excel-templates/" + type + ".xlsx").getContentAsByteArray();
    }

    @ParameterizedTest
    @CsvSource({
            "DEPOSIT, 입금, 5, 거래번호",
            "EXPENSE, 운영비, 4, 금액",
            "LEGACY_CONTRACT, 계약대장, 18, 납부일",
            "LEGACY_PAYMENT, 수납대장, 7, 거래번호"
    })
    @DisplayName("F-09 다운로드 양식 네 종류의 시트와 제목 행을 읽는다")
    void readsTemplates(String type, String name, int count, String last) throws IOException {
        ExcelFile file = reader.read(name + ".xlsx", template(type));
        assertThat(file.sheets()).hasSize(1);

        ExcelSheet sheet = file.sheets().getFirst();
        assertThat(sheet.sheetName()).isEqualTo(name);
        assertThat(sheet.rows()).hasSize(1);

        ExcelRow header = sheet.rows().getFirst();
        assertThat(header.rowNo()).isEqualTo(1);
        assertThat(header.values()).hasSize(count);
        assertThat(header.value(count)).isEqualTo(last);
    }

    @Test
    @DisplayName("F-09 원본 바이트가 같으면 파일명을 바꿔도 해시가 같다")
    void hashesOriginalBytes() throws IOException {
        byte[] data = template("DEPOSIT");
        String hash = reader.read("입금.xlsx", data).fileHash();

        assertThat(hash).matches("[0-9a-f]{64}");
        assertThat(reader.read("다른이름.XLSX", data).fileHash()).isEqualTo(hash);
        assertThat(reader.read("입금.xlsx", template("EXPENSE")).fileHash()).isNotEqualTo(hash);
    }

    @Test
    @DisplayName("F-09 모든 시트를 읽고 빈 행과 빈 칸 뒤의 원래 위치를 유지한다")
    void keepsPositions() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("입금");
            sheet.createRow(0).createCell(0).setCellValue("입금일");
            sheet.createRow(1).createCell(0).setCellValue("   ");

            Row row = sheet.createRow(4);
            row.createCell(0).setCellValue("2026-12-30");
            row.createCell(2).setCellValue("홍길동");
            row.createCell(3).setCellValue(-300000);
            row.createCell(4).setCellValue("00123");

            workbook.createSheet("추가").createRow(2).createCell(0).setCellValue("둘째 시트");

            ExcelFile file = reader.read("입금.xlsx", bytes(workbook));

            assertThat(file.sheets()).extracting(ExcelSheet::sheetName).containsExactly("입금", "추가");
            assertThat(file.sheets().getFirst().rows()).extracting(ExcelRow::rowNo).containsExactly(1, 5);

            ExcelRow result = file.sheets().getFirst().rows().getLast();

            assertThat(result.value(2)).isEmpty();
            assertThat(result.value(3)).isEqualTo("홍길동");
            assertThat(result.value(4)).isEqualTo("-300000");
            assertThat(result.value(5)).isEqualTo("00123");
            assertThat(file.sheets().get(1).rows().getFirst().rowNo()).isEqualTo(3);
        }
    }

    @Test
    @DisplayName("F-09 수식은 재계산하지 않고 저장된 값만 읽으며 오류 위치를 남긴다")
    void usesCachedValues() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Sheet sheet = workbook.createSheet("운영비");
            Row row = sheet.createRow(1);

            Cell amount = row.createCell(3);
            amount.setCellFormula("1+2");
            amount.setCellValue(77);

            Cell name = row.createCell(1);
            name.setCellFormula("B1");
            name.setCellValue("가동");

            Cell zero = row.createCell(2);
            zero.setCellFormula("1-1");
            zero.setCellValue(0);

            Row invalid = sheet.createRow(2);
            invalid.createCell(0).setCellFormula("1+1");

            XSSFCell missing = (XSSFCell) invalid.createCell(1);
            missing.setCellFormula("2+2");
            missing.getCTCell().setV("");

            invalid.createCell(3).setCellErrorValue(FormulaError.DIV0.getCode());

            ExcelSheet result = reader.read("운영비.xlsx", bytes(workbook)).sheets().getFirst();

            assertThat(result.rows()).hasSize(2);
            assertThat(result.rows().getFirst().value(4)).isEqualTo("77");
            assertThat(result.rows().getFirst().value(2)).isEqualTo("가동");
            assertThat(result.rows().getFirst().value(3)).isEqualTo("0");

            ExcelRow error = result.rows().getLast();
            assertThat(error.rowNo()).isEqualTo(3);
            assertThat(error.values()).isEmpty();
            assertThat(error.errors()).containsOnlyKeys(1, 2, 4);
        }
    }

    @Test
    @DisplayName("F-09 날짜와 번호 서식을 살리고 금액은 반올림하지 않는다")
    void readsFormattedNumbers() throws IOException {
        try (XSSFWorkbook workbook = new XSSFWorkbook()) {
            Row row = workbook.createSheet().createRow(0);

            Cell date = row.createCell(0);
            date.setCellValue(LocalDate.of(2026, 12, 30));
            date.setCellStyle(style(workbook, "yyyy-mm-dd"));

            Cell number = row.createCell(1);
            number.setCellValue(12);
            number.setCellStyle(style(workbook, "00000"));

            Cell money = row.createCell(3);
            money.setCellValue(1234.56);
            money.setCellStyle(style(workbook, "#,##0"));

            ExcelRow result = reader.read("입금.xlsx", bytes(workbook)).sheets().getFirst().rows().getFirst();

            assertThat(result.value(1)).isEqualTo("2026-12-30");
            assertThat(result.value(2)).isEqualTo("00012");
            assertThat(result.value(4)).isEqualTo("1234.56");
        }
    }

    private CellStyle style(XSSFWorkbook workbook, String format) {
        CellStyle style = workbook.createCellStyle();
        style.setDataFormat(workbook.createDataFormat().getFormat(format));
        return style;
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"입금.xls", "입금.xlsx.txt", "입금.csv"})
    @DisplayName("F-09 파일명이나 확장자가 잘못되면 거부한다")
    void rejectsInvalidName(String name) throws IOException {
        assertInvalid(name, template("DEPOSIT"));
    }

    private void assertInvalid(String name, byte[] content) {
        assertThatThrownBy(() -> reader.read(name, content))
                .isInstanceOfSatisfying(BusinessException.class,
                        e -> assertThat(e.getErrorCode()).isEqualTo(ErrorCode.INVALID_INPUT));
    }

    @Test
    @DisplayName("F-09 비어 있거나 손상된 파일과 확장자만 바꾼 파일을 거부한다")
    void rejectsInvalidContent() throws IOException {
        assertInvalid("입금.xlsx", null);
        assertInvalid("입금.xlsx", new byte[0]);
        assertInvalid("입금.xlsx", new byte[]{1, 2, 3});
        assertInvalid("입금.xlsx", new byte[]{80, 75, 3, 4, 0, 0, 0, 0});

        try (XSSFWorkbook workbook = new XSSFWorkbook(XSSFWorkbookType.XLSM)) {
            workbook.createSheet();
            assertInvalid("입금.xlsx", bytes(workbook));
        }
    }

}