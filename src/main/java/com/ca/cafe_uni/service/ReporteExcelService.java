package com.ca.cafe_uni.service;

import lombok.RequiredArgsConstructor;
import org.apache.poi.ss.usermodel.*;
import org.apache.poi.xssf.usermodel.XSSFWorkbook;
import org.springframework.stereotype.Service;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class ReporteExcelService {

    private final ReporteService reporteService;

    public byte[] generarReporteCompleto() throws IOException {
        try (Workbook workbook = new XSSFWorkbook()) {

            CellStyle estiloTitulo = crearEstiloTitulo(workbook);
            CellStyle estiloHeader = crearEstiloHeader(workbook);

            // ── Hoja 1: Más pedidos de hoy ──
            Sheet hoja1 = workbook.createSheet("Pedidos Hoy");
            llenarHojaLong(hoja1, reporteService.masPedidosHoy(),
                    "Productos más pedidos hoy", "Producto", "Unidades",
                    estiloTitulo, estiloHeader);

            // ── Hoja 2: Más pedidos de la semana ──
            Sheet hoja2 = workbook.createSheet("Pedidos Semana");
            llenarHojaLong(hoja2, reporteService.masPedidosSemana(),
                    "Productos más pedidos (últimos 7 días)", "Producto", "Unidades",
                    estiloTitulo, estiloHeader);

            // ── Hoja 3: Visitas por día ──
            Sheet hoja3 = workbook.createSheet("Visitas");
            llenarHojaLong(hoja3, reporteService.visitasUltimos7Dias(),
                    "Visitas de los últimos 7 días", "Fecha", "Cantidad",
                    estiloTitulo, estiloHeader);

            // ── Hoja 4: Visitas por dispositivo ──
            Sheet hoja4 = workbook.createSheet("Dispositivos");
            llenarHojaLong(hoja4, reporteService.visitasPorDispositivo(),
                    "Visitas por tipo de dispositivo", "Dispositivo", "Cantidad",
                    estiloTitulo, estiloHeader);

            ByteArrayOutputStream out = new ByteArrayOutputStream();
            workbook.write(out);
            return out.toByteArray();
        }
    }

    private void llenarHojaLong(Sheet hoja, Map<String, Long> datos, String titulo,
                                String col1, String col2,
                                CellStyle estiloTitulo, CellStyle estiloHeader) {
        int filaIdx = 0;

        Row filaTitulo = hoja.createRow(filaIdx++);
        Cell tituloCell = filaTitulo.createCell(0);
        tituloCell.setCellValue(titulo);
        tituloCell.setCellStyle(estiloTitulo);
        filaIdx++;

        Row header = hoja.createRow(filaIdx++);
        crearCelda(header, 0, col1, estiloHeader);
        crearCelda(header, 1, col2, estiloHeader);

        for (Map.Entry<String, Long> entry : datos.entrySet()) {
            Row fila = hoja.createRow(filaIdx++);
            fila.createCell(0).setCellValue(entry.getKey());
            fila.createCell(1).setCellValue(entry.getValue());
        }

        hoja.autoSizeColumn(0);
        hoja.autoSizeColumn(1);
    }

    private void crearCelda(Row fila, int col, String valor, CellStyle estilo) {
        Cell celda = fila.createCell(col);
        celda.setCellValue(valor);
        celda.setCellStyle(estilo);
    }

    private CellStyle crearEstiloTitulo(Workbook workbook) {
        CellStyle estilo = workbook.createCellStyle();
        Font fuente = workbook.createFont();
        fuente.setBold(true);
        fuente.setFontHeightInPoints((short) 14);
        estilo.setFont(fuente);
        return estilo;
    }

    private CellStyle crearEstiloHeader(Workbook workbook) {
        CellStyle estilo = workbook.createCellStyle();
        Font fuente = workbook.createFont();
        fuente.setBold(true);
        fuente.setColor(IndexedColors.WHITE.getIndex());
        estilo.setFont(fuente);
        estilo.setFillForegroundColor(IndexedColors.GREEN.getIndex());
        estilo.setFillPattern(FillPatternType.SOLID_FOREGROUND);
        return estilo;
    }
}