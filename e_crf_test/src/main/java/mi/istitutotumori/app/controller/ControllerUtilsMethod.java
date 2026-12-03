package mi.istitutotumori.app.controller;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.File;
import java.io.FileReader;
import java.io.FileWriter;
import java.io.IOException;
import java.io.InputStream;
import java.net.URISyntaxException;
import java.nio.charset.StandardCharsets;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType0Font;

import javafx.fxml.FXML;
import javafx.print.PrinterJob;
import javafx.scene.Scene;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.scene.web.WebEngine;
import javafx.scene.web.WebView;
import javafx.stage.Stage;
import javafx.scene.control.ButtonType;

/**
 * Metodi statici di supporto, richiamati da {@link RootController}, per la
 * gestione del tab "Help" dell'applicazione.
 * <p>
 * Espone {@link #showDocs()} che mostra una finestra con:
 * <ul>
 *   <li>una scheda <b>"Manuale Utente"</b> (predefinita), un manuale HTML moderno e leggibile
 *       ({@code /app/help/manual.html}), navigabile come una vera pagina web tramite {@link WebView};</li>
 *   <li>una scheda <b>"Note Tecniche (API)"</b>, che riporta l'estratto automatico dei commenti
 *       Javadoc dei sorgenti ({@code docs/AppDocs/javadoc.txt}, generato al volo se assente), utile
 *       per sviluppatori/manutentori.</li>
 * </ul>
 * Entrambe le schede offrono funzioni di ricerca, zoom, modalità scura, stampa ed esportazione PDF.
 *
 * @author Gianfranco Zanotti
 * @since 0.?.? (16.07.2026)
 */
public class ControllerUtilsMethod {
	
	/** Stato interno del semplice parser di commenti Javadoc usato da {@link #scanFolderForDocs(File, StringBuilder)}. */
	private enum State {
		/** Nessun commento Javadoc in corso di lettura. */
		OUTSIDE,
		/** Lettura in corso del corpo di un commento Javadoc ({@code /** ... * /}). */
		INSIDE
	}
	
	/**
	 * Mostra la finestra di documentazione con due schede: il manuale utente (HTML) e le
	 * note tecniche (estratto Javadoc dei sorgenti, generato al volo se mancante).
	 */
	@FXML
	protected static void showDocs() {
		try {
			Tab manualTab = buildManualTab();
			Tab technicalTab = buildTechnicalNotesTab();

			TabPane tabPane = new TabPane(manualTab, technicalTab);
			tabPane.getTabs().forEach(t -> t.setClosable(false));

			Stage stage = new Stage();
			stage.setTitle("Documentazione — e_crf");
			stage.setScene(new Scene(tabPane, 1000, 720));
			stage.show();

		} catch (Exception e) {
			e.printStackTrace();
		}
	}

	/**
	 * Costruisce la scheda "Manuale Utente": carica {@code /app/help/manual.html} in una
	 * {@link WebView} (navigazione web-like, stile "webapp moderna") con toolbar di ricerca,
	 * zoom, modalità scura, stampa ed esportazione PDF.
	 */
	private static Tab buildManualTab() {
		WebView webView = new WebView();
		WebEngine engine = webView.getEngine();
		// Contenuto letto dal classpath (anche da jar) in UTF-8: evita problemi con URL "jar:" e codifica.
		engine.loadContent(loadManualHtml(), "text/html");

		TextField searchField = new TextField();
		searchField.setPromptText("Cerca nel manuale…");

		Button searchBtn = new Button("Trova");
		searchBtn.setOnAction(e -> findInWebView(engine, searchField.getText()));
		searchField.setOnAction(e -> findInWebView(engine, searchField.getText()));

		Button zoomIn = new Button("Zoom +");
		Button zoomOut = new Button("Zoom -");
		zoomIn.setOnAction(e -> webView.setZoom(webView.getZoom() + 0.1));
		zoomOut.setOnAction(e -> webView.setZoom(Math.max(0.3, webView.getZoom() - 0.1)));

		Button darkModeBtn = new Button("Dark Mode");
		darkModeBtn.setOnAction(e -> {
			boolean toDark = darkModeBtn.getText().equals("Dark Mode");
			engine.executeScript(
					"document.documentElement.classList." + (toDark ? "add" : "remove") + "('dark')");
			darkModeBtn.setText(toDark ? "Light Mode" : "Dark Mode");
		});

		Button printBtn = new Button("Stampa");
		printBtn.setOnAction(e -> printNode(webView));

		Button exportPdfBtn = new Button("Esporta PDF");
		exportPdfBtn.setOnAction(e -> {
			try {
				String text = (String) engine.executeScript("document.body.innerText");
				exportPdf(text, "manuale_utente.pdf");
			} catch (Exception ex) {
				ex.printStackTrace();
			}
		});

		ToolBar toolbar = new ToolBar(
				new Label("Trova:"), searchField, searchBtn,
				new Separator(),
				zoomIn, zoomOut,
				new Separator(),
				darkModeBtn,
				new Separator(),
				printBtn,
				exportPdfBtn);

		BorderPane root = new BorderPane();
		root.setTop(toolbar);
		root.setCenter(webView);

		Tab tab = new Tab("Manuale Utente", root);
		return tab;
	}

	/**
	 * Esegue una ricerca testuale "best effort" all'interno della pagina HTML caricata nel
	 * {@link WebEngine}, evidenziandone la prima occorrenza tramite {@code window.find}.
	 */
	private static void findInWebView(WebEngine engine, String query) {
		if (query == null || query.isBlank()) {
			return;
		}
		String escaped = query.replace("\\", "\\\\").replace("'", "\\'");
		engine.executeScript("window.find && window.find('" + escaped + "')");
	}

	/**
	 * Costruisce la scheda "Note Tecniche (API)": estratto Javadoc dei sorgenti, con le stesse
	 * funzioni di ricerca/zoom/stampa/PDF già presenti nella versione precedente.
	 */
	private static Tab buildTechnicalNotesTab() throws Exception {
		// 1) Preferisce il file incluso nel jar (/app/help/javadoc.txt)
		String content = readClasspathText("/app/help/javadoc.txt");

		// 2) Fallback: file esterno in <cartella di lavoro>/docs/AppDocs/javadoc.txt, generato al volo se assente
		if (content == null) {
			File docsFolder = new File(System.getProperty("user.dir") + "/docs/AppDocs");
			if (!docsFolder.exists()) {
				docsFolder.mkdirs();
			}
			File outputTxt = new File(docsFolder, "javadoc.txt");
			if (!outputTxt.exists()) {
				File srcFolder = new File("src");
				if (!srcFolder.exists()) {
					System.out.println("ATTENZIONE: la cartella 'src' non è stata trovata!");
				} else {
					collectJavaDocs(srcFolder, outputTxt);
				}
			}
			content = outputTxt.exists()
					? java.nio.file.Files.readString(outputTxt.toPath())
					: "Documentazione tecnica non disponibile.";
		}

		// --- AREA TESTO ---
		TextArea textArea = new TextArea(content);
		textArea.setEditable(false);
		textArea.setStyle("-fx-font-family: Consolas; -fx-font-size: 1.4em; -fx-padding: 10;");

		ScrollPane scrollPane = new ScrollPane(textArea);
		scrollPane.setFitToWidth(true);
		scrollPane.setFitToHeight(true);

		// --- TOOLBAR ---
		TextField searchField = new TextField();
		searchField.setPromptText("Cerca…");

		Button searchBtn = new Button("Trova");
		searchBtn.setOnAction(e -> {
			String text = textArea.getText().toLowerCase();
			String query = searchField.getText().toLowerCase();
			if (query.isEmpty() || !text.contains(query)) {
				return;
			}

			int idx = text.indexOf(query, textArea.getCaretPosition());
			if (idx == -1) {
				idx = text.indexOf(query);
			}

			textArea.selectRange(idx, idx + query.length());
		});

		Button zoomIn = new Button("Zoom +");
		Button zoomOut = new Button("Zoom -");

		zoomIn.setOnAction(e -> textArea.setStyle(
				"-fx-font-family: Consolas; -fx-font-size: " + (getFontSize(textArea) + 2) + "px;"
				));
		zoomOut.setOnAction(e -> textArea.setStyle(
				"-fx-font-family: Consolas; -fx-font-size: " + (getFontSize(textArea) - 2) + "px;"
				));

		Button darkModeBtn = new Button("Dark Mode");
		darkModeBtn.setOnAction(e -> {
			boolean dark = darkModeBtn.getText().equals("Dark Mode");

			if (dark) {
				textArea.setStyle("""
						    -fx-font-family: Consolas;
						    -fx-font-size: 1.4em;
						    -fx-control-inner-background: #1e1e1e;
						    -fx-text-fill: #e0e0e0;
						    -fx-padding: 10;
						""");
				darkModeBtn.setText("Light Mode");
			} else {
				textArea.setStyle("""
						    -fx-font-family: Consolas;
						    -fx-font-size: 1.4em;
						    -fx-control-inner-background: white;
						    -fx-text-fill: black;
						    -fx-padding: 10;
						""");
				darkModeBtn.setText("Dark Mode");
			}
		});

		Button printBtn = new Button("Stampa");
		printBtn.setOnAction(e -> printTextArea(textArea));

		Button exportPdfBtn = new Button("Esporta PDF");
		exportPdfBtn.setOnAction(e -> {
			try {
				exportPdf(textArea.getText(), "documentazione.pdf");
			} catch (Exception e1) {
				e1.printStackTrace();
			}
		});

		// ---- BAR ----
		ToolBar toolbar = new ToolBar(
				new Label("Trova:"), searchField, searchBtn,
				new Separator(),
				zoomIn, zoomOut,
				new Separator(),
				darkModeBtn,
				new Separator(),
				printBtn,
				exportPdfBtn
				);

		BorderPane root = new BorderPane();
		root.setTop(toolbar);
		root.setCenter(scrollPane);

		return new Tab("Note Tecniche (API)", root);
	}
	
	/**
	 * Genera il file di testo con l'estratto della Javadoc, scansionando ricorsivamente
	 * la cartella sorgente.
	 * @param file la cartella radice da cui iniziare la scansione (tipicamente {@code src})
	 * @param outputTxt il file di output in cui scrivere l'estratto
	 * @throws Exception in caso di errore di lettura/scrittura dei file
	 */
	private static void collectJavaDocs(File file, File outputTxt) throws Exception {
		StringBuilder sb = new StringBuilder();

		scanFolderForDocs(file, sb);

		try (BufferedWriter writer = new BufferedWriter(new FileWriter(outputTxt))) {
			writer.write(sb.toString());
		}
	}
	
	/**
	 * Scansiona ricorsivamente una cartella (escludendo le cartelle chiamate "uml")
	 * ed estrae, da ogni file {@code .java} trovato, il testo dei commenti Javadoc
	 * ({@code /** ... * /}), appendendolo al buffer di output.
	 * @param file il file o la cartella correntemente visitati
	 * @param sb il buffer in cui accumulare il testo estratto
	 * @throws Exception in caso di errore di lettura dei file
	 */
	private static void scanFolderForDocs(File file, StringBuilder sb) throws Exception {
		if (file.isDirectory()) {
			// ESCLUDI DIRECTORY (es: "uml")
		    if (file.getName().equalsIgnoreCase("uml")) {
		    	System.out.printf("file escluso : %s", file.getName());
		        return;
		    }
		    
			for (File f : file.listFiles()) {
				scanFolderForDocs(f, sb);
			}
			return;
		}

		if (!file.getName().endsWith(".java")) {
			return;
		}

		sb.append("──────────────────────────────────────────\n");
		sb.append(" FILE: ").append(file.getName()).append("\n");
		sb.append("──────────────────────────────────────────\n\n");

		State state = State.OUTSIDE;

		try (BufferedReader br = new BufferedReader(new FileReader(file))) {
			String line;

			while ((line = br.readLine()) != null) {
				String trim = line.trim();

				switch (state) {

				case OUTSIDE:
					if (trim.startsWith("/**")) {
						state = State.INSIDE;
					}
					break;

				case INSIDE:
					if (trim.endsWith("*/")) {
						state = State.OUTSIDE;
						sb.append("\n");
					} else {
						if (trim.startsWith("*")) {
							trim = trim.substring(1).trim();
						}
						sb.append(trim).append("\n");
					}
					break;
				}
			}
		}

		sb.append("\n\n");
	}
	
	/**
	 * Invia il contenuto della {@link TextArea} alla stampante di sistema, dopo aver
	 * mostrato il dialogo di stampa nativo.
	 * @param textArea l'area di testo da stampare
	 */
	private static void printTextArea(TextArea textArea) {
		PrinterJob job = PrinterJob.createPrinterJob();
		if (job == null) {
			Alert alert = new Alert(Alert.AlertType.ERROR, "Nessuna stampante disponibile!", ButtonType.OK);
			alert.showAndWait();
			return;
		}

		boolean proceed = job.showPrintDialog(null);
		if (proceed) {

			boolean wrap = textArea.isWrapText();
			textArea.setWrapText(false);

			boolean success = job.printPage(textArea);

			textArea.setWrapText(wrap);

			if (success) {
				job.endJob();
				Alert alert = new Alert(Alert.AlertType.INFORMATION, "Stampa completata", ButtonType.OK);
				alert.showAndWait();
			} else {
				Alert alert = new Alert(Alert.AlertType.ERROR, "Errore durante la stampa", ButtonType.OK);
				alert.showAndWait();
			}
		}
	}

	/**
	 * Invia il contenuto di un qualsiasi {@link javafx.scene.Node} (es. una {@link WebView})
	 * alla stampante di sistema, dopo aver mostrato il dialogo di stampa nativo.
	 * @param node il nodo da stampare
	 */
	private static void printNode(javafx.scene.Node node) {
		PrinterJob job = PrinterJob.createPrinterJob();
		if (job == null) {
			new Alert(Alert.AlertType.ERROR, "Nessuna stampante disponibile!", ButtonType.OK).showAndWait();
			return;
		}

		boolean proceed = job.showPrintDialog(null);
		if (proceed) {
			boolean success = job.printPage(node);
			if (success) {
				job.endJob();
				new Alert(Alert.AlertType.INFORMATION, "Stampa completata", ButtonType.OK).showAndWait();
			} else {
				new Alert(Alert.AlertType.ERROR, "Errore durante la stampa", ButtonType.OK).showAndWait();
			}
		}
	}

	/**
	 * Esporta un testo in un file PDF (accanto al jar in esecuzione, nella cartella {@code docs/AppDocs}),
	 * con a-capo automatico e paginazione.
	 * @param text il testo da esportare
	 * @param fileName il nome del file PDF da generare (es. {@code "manuale_utente.pdf"})
	 */
	@SuppressWarnings("resource")
	private static void exportPdf(String text, String fileName) {
		String jarDir;
		try {
			jarDir = new File(
					RootController.class
							.getProtectionDomain()
							.getCodeSource()
							.getLocation()
							.toURI()
			).getParent();
		} catch (URISyntaxException e) {
			jarDir = System.getProperty("user.dir");
		}

		File pdfFile = new File(jarDir + File.separator + "docs/AppDocs" + File.separator + fileName);

		// crea cartella se non esiste
		File parent = pdfFile.getParentFile();
		if (!parent.exists()) {
		    parent.mkdirs();
		}

	    try (PDDocument doc = new PDDocument()) {

	        // 🔹 font Unicode
	        PDType0Font font = PDType0Font.load(doc, new File("C:/Windows/Fonts/arial.ttf"));

	        float fontSize = 12;
	        float leading = 1.5f * fontSize;

	        float margin = 50;

	        PDPage page = new PDPage();
	        doc.addPage(page);

	        PDPageContentStream content = new PDPageContentStream(doc, page);
	        content.setFont(font, fontSize);
	        content.beginText();

	        float yStart = page.getMediaBox().getHeight() - margin;
	        float yPosition = yStart;

	        float width = page.getMediaBox().getWidth() - 2 * margin;

	        content.newLineAtOffset(margin, yPosition);

	        for (String line : text.split("\n")) {
	        	
	        	 line = line.replace("\t", "    ");
	        	 line = line.replace("\r", ""); 

	            String[] words = line.split(" ");
	            StringBuilder currentLine = new StringBuilder();

	            for (String word : words) {

	                String testLine = currentLine + word + " ";
	                float size = font.getStringWidth(testLine) / 1000 * fontSize;

	                if (size > width) {

	                    // 🔹 controllo fine pagina
	                    if (yPosition <= margin) {
	                        content.endText();
	                        content.close();

	                        page = new PDPage();
	                        doc.addPage(page);

	                        content = new PDPageContentStream(doc, page);
	                        content.setFont(font, fontSize);
	                        content.beginText();

	                        yPosition = page.getMediaBox().getHeight() - margin;
	                        content.newLineAtOffset(margin, yPosition);
	                    }

	                    content.showText(currentLine.toString());
	                    content.newLineAtOffset(0, -leading);
	                    yPosition -= leading;

	                    currentLine = new StringBuilder(word + " ");

	                } else {
	                    currentLine.append(word).append(" ");
	                }
	            }

	            // 🔹 ultima parte della riga
	            if (yPosition <= margin) {
	                content.endText();
	                content.close();

	                page = new PDPage();
	                doc.addPage(page);

	                content = new PDPageContentStream(doc, page);
	                content.setFont(font, fontSize);
	                content.beginText();

	                yPosition = page.getMediaBox().getHeight() - margin;
	                content.newLineAtOffset(margin, yPosition);
	            }

	            content.showText(currentLine.toString());
	            content.newLineAtOffset(0, -leading);
	            yPosition -= leading;
	        }

	        content.endText();
	        content.close();

	        doc.save(pdfFile);

	        new Alert(Alert.AlertType.INFORMATION,
	                "PDF generato correttamente.\nLo trovi in: " + pdfFile.getAbsolutePath(),
	                ButtonType.OK).showAndWait();

	    } catch (Exception ex) {
	        ex.printStackTrace();
	        new Alert(Alert.AlertType.ERROR,
	                "Errore imprevisto nella generazione del PDF",
	                ButtonType.OK).showAndWait();
	    }
	}
	
	/**
	 * Estrae in pixel la dimensione del font corrente dalla proprietà CSS {@code -fx-font-size}
	 * impostata sull'area di testo.
	 * @param area l'area di testo da cui leggere lo stile
	 * @return la dimensione del font in pixel, oppure {@code 14} se non determinabile
	 */
	private static int getFontSize(TextArea area) {
		String style = area.getStyle();
		int i = style.indexOf("font-size:");
		if (i == -1) {
			return 14;
		}
		String sub = style.substring(i + 10).trim();
		return Integer.parseInt(sub.substring(0, sub.indexOf("px")).trim());
	}

	/**
	 * Legge una risorsa testuale dal classpath (UTF-8).
	 * @param path percorso assoluto della risorsa (es. {@code /app/help/javadoc.txt})
	 * @return il contenuto, oppure {@code null} se la risorsa non esiste
	 */
	private static String readClasspathText(String path) {
		try (InputStream is = ControllerUtilsMethod.class.getResourceAsStream(path)) {
			if (is == null) {
				return null;
			}
			return new String(is.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			e.printStackTrace();
			return null;
		}
	}

	/**
	 * Legge il manuale HTML ({@code /app/help/manual.html}) dal classpath in UTF-8.
	 * In caso di risorsa mancante restituisce una pagina di errore visibile all'utente.
	 * @return il contenuto HTML del manuale
	 */
	private static String loadManualHtml() {
		try (InputStream is = ControllerUtilsMethod.class.getResourceAsStream("/app/help/manual.html")) {
			if (is == null) {
				return "<html><body><h2>Manuale non trovato</h2><p>Risorsa /app/help/manual.html assente nel pacchetto.</p></body></html>";
			}
			return new String(is.readAllBytes(), StandardCharsets.UTF_8);
		} catch (IOException e) {
			e.printStackTrace();
			return "<html><body><h2>Errore nel caricamento del manuale</h2><p>" + e.getMessage() + "</p></body></html>";
		}
	}
}
