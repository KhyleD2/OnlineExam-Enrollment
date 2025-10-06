package views;

import dao.DatabaseConnection;
import dao.ExamScheduleDAO;
import java.awt.*;
import java.sql.*;
import javax.swing.*;

public class PaymentForm extends JDialog {

    //private final Connection conn;
    private final int studentId;
private final int registrationId;
private final int examId;
private final String examName;
private final int amount;

    public PaymentForm(Frame owner, Connection conn, int studentId, int registrationId, int examId, String examName, int examFee) {
    super(owner, "Payment - " + examName, true);
    this.studentId = studentId;
    this.registrationId = registrationId;
    this.examId = examId;
    this.examName = examName;
    this.amount = examFee;
    initUI();
}

    private void initUI() {
        setSize(420, 350);
        setLocationRelativeTo(getOwner());
        setLayout(new BorderLayout());

        JPanel main = new JPanel(new GridBagLayout());
        main.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        GridBagConstraints gbc = new GridBagConstraints();
        gbc.insets = new Insets(8, 8, 8, 8);
        gbc.fill = GridBagConstraints.HORIZONTAL;

        gbc.gridx = 0;
        gbc.gridy = 0;
        gbc.gridwidth = 2;
        JLabel lblExam = new JLabel("Exam: " + examName);
        lblExam.setFont(new Font("Arial", Font.BOLD, 14));
        main.add(lblExam, gbc);

        gbc.gridy = 1;
        main.add(new JLabel("Exam Fee: ₱" + amount), gbc);

        gbc.gridwidth = 1;
        gbc.gridy = 2;
        gbc.gridx = 0;
        main.add(new JLabel("Payment Amount (₱):"), gbc);
        gbc.gridx = 1;
        JTextField amountField = new JTextField(String.valueOf(amount));
        main.add(amountField, gbc);

        gbc.gridx = 0;
        gbc.gridy = 3;
        main.add(new JLabel("Payment Method:"), gbc);
        gbc.gridx = 1;
        JComboBox<String> methodBox = new JComboBox<>(
                new String[] { "GCash", "Credit Card", "PayMaya", "Bank Transfer", "Cash" });
        main.add(methodBox, gbc);

        gbc.gridx = 0;
        gbc.gridy = 4;
        main.add(new JLabel("Reference #:"), gbc);
        gbc.gridx = 1;
        JTextField refField = new JTextField();
        main.add(refField, gbc);

        JButton btnConfirm = new JButton("Confirm Payment");
        gbc.gridx = 0;
        gbc.gridy = 5;
        gbc.gridwidth = 2;
        main.add(btnConfirm, gbc);

        add(main, BorderLayout.CENTER);

        btnConfirm.addActionListener(e -> processPayment(amountField, methodBox, refField));
    }

   
private void processPayment(JTextField amountField, JComboBox<String> methodBox, JTextField refField) {
    String method = (String) methodBox.getSelectedItem();
    String ref = refField.getText().trim();
    
    if (ref.isEmpty()) {
        JOptionPane.showMessageDialog(this, "Please enter a reference number.", "Validation Error",
                JOptionPane.WARNING_MESSAGE);
        return;
    }
    
    double paymentAmount;
    try {
        paymentAmount = Double.parseDouble(amountField.getText().trim());
        if (paymentAmount < amount) {
            JOptionPane.showMessageDialog(this, "Payment amount must be at least ₱" + amount, "Error",
                    JOptionPane.ERROR_MESSAGE);
            return;
        }
    } catch (NumberFormatException ex) {
        JOptionPane.showMessageDialog(this, "Invalid amount.", "Error", JOptionPane.ERROR_MESSAGE);
        return;
    }
    
    Connection conn = null;
    try {
        conn = DatabaseConnection.getConnection();
        
        if (conn == null) {
            JOptionPane.showMessageDialog(this, "Cannot connect to database. Check if MySQL is running.", 
                    "Connection Error", JOptionPane.ERROR_MESSAGE);
            return;
        }
        
        conn.setAutoCommit(false);
        
        PreparedStatement ps = conn.prepareStatement(
                "INSERT INTO payments (student_id, amount, payment_method, reference_no) VALUES (?, ?, ?, ?)");
        ps.setInt(1, studentId);
        ps.setDouble(2, paymentAmount);
        ps.setString(3, method);
        ps.setString(4, ref);
        ps.executeUpdate();
        
        // If registrationId is 0, update ALL unpaid exams and create schedules for each
        if (registrationId == 0 && examId == 0) {
            // Get all unpaid exam IDs for this student
            PreparedStatement getUnpaid = conn.prepareStatement(
                "SELECT id, exam_id FROM student_exams WHERE student_id = ? AND is_paid = 0");
            getUnpaid.setInt(1, studentId);
            ResultSet unpaidExams = getUnpaid.executeQuery();
            
            // Update all unpaid exams to paid
            PreparedStatement updateAll = conn.prepareStatement(
                "UPDATE student_exams SET is_paid = 1 WHERE student_id = ? AND is_paid = 0");
            updateAll.setInt(1, studentId);
            updateAll.executeUpdate();
            
            conn.commit();
            
            // Create schedules for each exam
            ExamScheduleDAO scheduleDAO = new ExamScheduleDAO();
            int schedulesCreated = 0;
            while (unpaidExams.next()) {
                int eId = unpaidExams.getInt("exam_id");
                System.out.println("Creating schedule for studentId=" + studentId + ", examId=" + eId);
                boolean created = scheduleDAO.autoAssignSchedule(studentId, eId);
                System.out.println("Schedule created: " + created);
                if (created) schedulesCreated++;
            }
            
            JOptionPane.showMessageDialog(this, 
                "Payment successful!\n" + schedulesCreated + " exam schedule(s) assigned.",
                "Success", JOptionPane.INFORMATION_MESSAGE);
            
        } else {
            // Single exam payment
            if (registrationId == 0) {
    PreparedStatement updateAll = conn.prepareStatement(
            "UPDATE student_exams SET is_paid = 1 WHERE student_id = ? AND is_paid = 0");
    updateAll.setInt(1, studentId);
    updateAll.executeUpdate();
} else {
    // Update specific exam
    PreparedStatement updateExam = conn.prepareStatement(
            "UPDATE student_exams SET is_paid = 1 WHERE id = ?");
    updateExam.setInt(1, registrationId);
    updateExam.executeUpdate();
}
            
            conn.commit();
            
            ExamScheduleDAO scheduleDAO = new ExamScheduleDAO();
            boolean scheduleCreated = scheduleDAO.autoAssignSchedule(studentId, examId);
            
            if (scheduleCreated) {
                String scheduleDetails = scheduleDAO.getScheduleDetails(studentId, examId);
                JOptionPane.showMessageDialog(this,
                    "Payment successful!\n\n" + (scheduleDetails != null ? scheduleDetails : "Schedule assigned."),
                    "Success", JOptionPane.INFORMATION_MESSAGE);
            } else {
                JOptionPane.showMessageDialog(this, "Payment successful!", "Success", 
                    JOptionPane.INFORMATION_MESSAGE);
            }
        }
        
        dispose();
        
    } catch (SQLException ex) {
        if (conn != null) {
            try { conn.rollback(); } catch (SQLException ignored) {}
        }
        ex.printStackTrace();
        JOptionPane.showMessageDialog(this, "Database error: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
    } finally {
        if (conn != null) {
            try { 
                conn.setAutoCommit(true);
                conn.close();
            } catch (SQLException ignored) {}
        }
    }
}

}
   


   
    



