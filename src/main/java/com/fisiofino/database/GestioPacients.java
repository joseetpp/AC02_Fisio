package com.fisiofino.database;

import java.sql.Connection;
import java.sql.Date;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import com.fisiofino.model.MalaltiaPacient;
import com.fisiofino.model.Pacient;
public class GestioPacients {

//Apartat 1: Insercions a partir del XML
    public int CreatePatient(Pacient p) throws SQLException {

// Si ya existe, devolvemos su ID actual para no duplicar
        Pacient existent = findBydniNie(p.getDni());
        if (existent != null) {
            return existent.getIdPatient();
        }

        int idPacient = 0;
        String sql = "INSERT INTO patient (given_name, family_name, nif, birth_date, gender, address, city, postal_code, country, telephone, email) "
                   + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)";

        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {

            ps.setString(1, p.getGivenName());
            ps.setString(2, p.getFamilyName());
            ps.setString(3, p.getDni());
            ps.setDate(4, p.getBirthDate() != null ? Date.valueOf(p.getBirthDate()) : null);
            ps.setString(5, p.getGender());
            ps.setString(6, p.getAddress());
            ps.setString(7, p.getCity());
            ps.setString(8, p.getPostalCode());
            ps.setString(9, p.getCountry());
            ps.setString(10, p.getTelephone());
            ps.setString(11, p.getEmail());

            ps.executeUpdate();

            // Recuperamos el id_patient que ha generado PostgreSQL
            try (ResultSet rs = ps.getGeneratedKeys()) {
                if (rs.next()) {
                    idPacient = rs.getInt(1);
                }
            }
        }
        return idPacient;
    }

    public boolean CreateMalaltia(MalaltiaPacient mp) throws SQLException {

        if (findMalaltia(mp.getCode())) {
            return false;
        }

        String sql = "INSERT INTO disease (snomed_code, name) VALUES (?, ?)";
        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, mp.getCode());
            ps.setString(2, mp.getName());
            return ps.executeUpdate() > 0;
        }
    }    

    public boolean CreateMalaltiaPacient(MalaltiaPacient mp) throws SQLException {

        Pacient p = findBydniNie(mp.getDniPacient());
        if (p == null) {
            return false;
        }

        // Evitamos duplicar si ya tiene esa enfermedad activa
        if (findMalaltiaPacient(mp.getDniPacient(), mp.getCode(), "Activo")) {
            return false;
        }

        String sql = "INSERT INTO patient_disease (id_patient, snomed_code, status, treatment) VALUES (?, ?, ?, ?)";
        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setInt(1, p.getIdPatient());
            ps.setString(2, mp.getCode());
            ps.setString(3, mp.getStatus());
            ps.setString(4, mp.getTreatment());
            return ps.executeUpdate() > 0;
        }
    }    

//Apartat 2: Cerca de pacient per DNI
    public Pacient findBydniNie(String dni_nie) throws SQLException {
        Pacient p = null;
        String sql = "SELECT * FROM patient WHERE nif = ?";

        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, dni_nie);
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    p = mapejarPacient(rs);
                }
            }
        }
        return p;
    }

//Apartat 3: Malalties del pacient
    public List<MalaltiaPacient> findDiseaseBydniNie(String dni_nie) throws SQLException {
        List<MalaltiaPacient> malaltiespacient = new ArrayList<>();
        String sql = "SELECT p.id_patient, p.nif, p.given_name, p.family_name, d.snomed_code, d.name, pd.status, pd.treatment "
                   + "FROM patient p "
                   + "JOIN patient_disease pd ON p.id_patient = pd.id_patient "
                   + "JOIN disease d ON pd.snomed_code = d.snomed_code "
                   + "WHERE p.nif = ?";

        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, dni_nie);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    MalaltiaPacient mp = new MalaltiaPacient();
                    mp.setIdPatient(rs.getInt("id_patient"));
                    mp.setDniPacient(rs.getString("nif"));
                    mp.setNomPacient(rs.getString("given_name"));
                    mp.setCognomsPacient(rs.getString("family_name"));
                    mp.setCode(rs.getString("snomed_code"));
                    mp.setName(rs.getString("name"));
                    mp.setStatus(rs.getString("status"));
                    mp.setTreatment(rs.getString("treatment"));
                    malaltiespacient.add(mp);
                }
            }
        }
        return malaltiespacient;
    }

    // Apartat 4: Llistar tots els pacients
    public List<Pacient> findAllPacients() throws SQLException {
        List<Pacient> pacients = new ArrayList<>();
        String sql = "SELECT * FROM patient";

        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {

            while (rs.next()) {
                pacients.add(mapejarPacient(rs));
            }
        }
        return pacients;
    }

    // Apartat 5: Modificar l'estat d'una malaltia d'un pacient
    public boolean updateStatus(int idPacient, String snomedCode, String status) throws SQLException {
        String sql = "UPDATE patient_disease SET status = ? WHERE id_patient = ? AND snomed_code = ?";

        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, status);
            ps.setInt(2, idPacient);
            ps.setString(3, snomedCode);
            return ps.executeUpdate() > 0;
        }
    }

    // Funcions accesoris
    public boolean findMalaltia(String SnomedCode) throws SQLException {
        String sql = "SELECT 1 FROM disease WHERE snomed_code = ?";
        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, SnomedCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    public boolean findMalaltiaPacient(String dniPacient, String SnomedCode, String status) throws SQLException {
        String sql = "SELECT 1 FROM patient_disease pd "
                   + "JOIN patient p ON pd.id_patient = p.id_patient "
                   + "WHERE p.nif = ? AND pd.snomed_code = ? AND pd.status = ?";
        try (Connection conn = Connexio.gConnection();
             PreparedStatement ps = conn.prepareStatement(sql)) {

            ps.setString(1, dniPacient);
            ps.setString(2, SnomedCode);
            ps.setString(3, status);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    // Mètode privat auxiliar per no repetir codi entre findBydniNie i findAllPacients
    private Pacient mapejarPacient(ResultSet rs) throws SQLException {
        Pacient p = new Pacient();
        p.setIdPatient(rs.getInt("id_patient"));
        p.setGivenName(rs.getString("given_name"));
        p.setFamilyName(rs.getString("family_name"));
        p.setDni(rs.getString("nif"));
        Date sqlDate = rs.getDate("birth_date");
        if (sqlDate != null) {
            p.setBirthDate(sqlDate.toLocalDate());
        }
        p.setGender(rs.getString("gender"));
        p.setAddress(rs.getString("address"));
        p.setCity(rs.getString("city"));
        p.setPostalCode(rs.getString("postal_code"));
        p.setCountry(rs.getString("country"));
        p.setTelephone(rs.getString("telephone"));
        p.setEmail(rs.getString("email"));
        return p;
    }
}