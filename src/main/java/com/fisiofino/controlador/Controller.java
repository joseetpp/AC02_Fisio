package com.fisiofino.controlador;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.SQLException;
import java.util.List;

import javax.xml.parsers.ParserConfigurationException;
import org.xml.sax.SAXException;

import com.fisiofino.LectorXML;
import com.fisiofino.database.GestioPacients;
import com.fisiofino.model.MalaltiaPacient;
import com.fisiofino.model.Pacient;
import com.fisiofino.vista.MenuView;

public class Controller {

    private final MenuView vista;
    private final GestioPacients gestiopacients;

    public Controller(MenuView vista, GestioPacients gestiopacients) {
        this.vista = vista;
        this.gestiopacients = gestiopacients;
    }

    public void inicia() {
        vista.mostraBenvinguda();
        boolean sortir = false;

        while (!sortir) {
            vista.MenuOpcions();
            try {
                String opcio = vista.demanaOpcio();
                if (opcio == null) break;

                switch (opcio.toUpperCase()) {
                    case "1":
                        carregarXml();
                        break;
                    case "2":
                        consultarInfoPersonal();
                        break;
                    case "3":
                        consultarInfoMedica();
                        break;
                    case "4":
                        consultarTots();
                        break;
                    case "5":
                        modificarEstat();
                        break;
                    case "X":
                        sortir = true;
                        break;
                    default:
                        vista.mostraError("Opció no vàlida");
                }
            } catch (IOException e) {
                vista.mostraError("Error de lectura: " + e.getMessage());
                sortir = true;
            } catch (Exception e) {
                vista.mostraError(e.toString());
            }
        }

        vista.mostraMissatge("Fins aviat!");
    }

    // 1. Carregar informació del fitxer XML
    private void carregarXml() throws IOException, ParserConfigurationException, SAXException, SQLException {
        String ruta = vista.demana("Introdueix la ruta del fitxer XML (ex: pacientes_bluebutton.xml): ");
        Path pathXml = Path.of(ruta);

        if (!Files.exists(pathXml)) {
            vista.mostraError("El fitxer XML no existeix a la ruta indicada.");
            return;
        }

        // 1. Llegir i inserir pacients sense duplicar
        List<Pacient> pacients = LectorXML.llegirPacients(pathXml);
        for (Pacient p : pacients) {
            if (gestiopacients.findBydniNie(p.getDni()) == null) {
                gestiopacients.CreatePatient(p);
            }
        }

        // 2. Llegir malalties, inserir al catàleg i vincular al pacient
        List<MalaltiaPacient> malalties = LectorXML.llegirMalalties(pathXml);
        for (MalaltiaPacient mp : malalties) {
            if (!gestiopacients.findMalaltia(mp.getCode())) {
                gestiopacients.CreateMalaltia(mp);
            }
            if (!gestiopacients.findMalaltiaPacient(mp.getDniPacient(), mp.getCode(), mp.getStatus())) {
                gestiopacients.CreateMalaltiaPacient(mp);
            }
        }

        vista.mostraMissatge("Càrrega del fitxer XML completada correctament.");
    }

    // 2. Consultar informació personal d'un pacient concret
    private void consultarInfoPersonal() throws IOException, SQLException {
        String dni = vista.demana("Introdueix el DNI/NIE del pacient: ");
        Pacient p = gestiopacients.findBydniNie(dni);

        if (p != null) {
            vista.mostraPacient(p);
        } else {
            vista.mostraError("No s'ha trobat cap pacient amb el DNI/NIE: " + dni);
        }
    }

    // 3. Consultar informació mèdica d'un pacient concret
    private void consultarInfoMedica() throws IOException, SQLException {
        String dni = vista.demana("Introdueix el DNI/NIE del pacient: ");
        List<MalaltiaPacient> malalties = gestiopacients.findDiseaseBydniNie(dni);

        if (malalties.isEmpty()) {
            vista.mostraMissatge("Aquest pacient no té malalties registrades o el DNI no existeix.");
        } else {
            vista.mostraMalaltiesPacient(malalties);
        }
    }

    // 4. Consultar tots els pacients
    private void consultarTots() throws SQLException {
        List<Pacient> pacients = gestiopacients.findAllPacients();
        if (pacients.isEmpty()) {
            vista.mostraMissatge("No hi ha pacients registrats a la base de dades.");
        } else {
            vista.mostraPacients(pacients);
        }
    }

    // 5. Modificar l'estat de la malaltia d'un pacient concret
    private void modificarEstat() throws IOException, SQLException {
        String dni = vista.demana("Introdueix el DNI/NIE del pacient: ");
        Pacient p = gestiopacients.findBydniNie(dni);

        if (p == null) {
            vista.mostraError("No s'ha trobat cap pacient amb aquest DNI/NIE.");
            return;
        }

        String snomed = vista.demana("Introdueix el codi SNOMED de la malaltia: ");
        String nouEstat = vista.demana("Introdueix el nou estat (ex: Activo, Controlado, Resuelto): ");

        boolean modificat = gestiopacients.updateStatus(p.getIdPatient(), snomed, nouEstat);
        if (modificat) {
            vista.mostraMissatge("Estat de la malaltia actualitzat correctament.");
        } else {
            vista.mostraError("No s'ha pogut actualitzar. Revisa que el pacient tingui aquesta malaltia.");
        }
    }
}