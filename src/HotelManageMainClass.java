import java.sql.Connection;
import java.sql.SQLException;
import java.util.Scanner;


public class HotelManageMainClass {
    public static void main(String[] args) {
        HotelBookingDAO dao= new HotelBookingDAO();
        Connection con=dao.connect();

        if(con!=null)
        {
            Scanner sc=new Scanner(System.in);

            dao.showAvailableRooms(con);
            System.out.println("\n==== HOTEL BOOKING MENU ====");
            System.out.print("Enter Booking ID: ");
            int bookingId = sc.nextInt();

            System.out.print("Enter Room ID to book: ");
            int roomId = sc.nextInt();

            System.out.print("Enter Customer ID: ");
            int customerId = sc.nextInt();

            System.out.print("Enter Booking Date (DD-MM-YYYY): ");
            String bookingDate = sc.next();

            System.out.println("\nProcessing your booking, please wait...\n");

            dao.processBooking(con,bookingId,roomId,customerId,bookingDate);
            try
            {
                con.close();
            }
            catch (SQLException e)
            {
                e.printStackTrace();
            }
        }

    }
}
