import java.sql.*;

//TIP To <b>Run</b> code, press <shortcut actionId="Run"/> or
// click the <icon src="AllIcons.Actions.Execute"/> icon in the gutter.
public class HotelBookingDAO {
    private static final String DRIVER = "oracle.jdbc.OracleDriver";
    private static final String URL = "jdbc:oracle:thin:@localhost:1521:orcl";
    private static final String USERNAME = "Hotel_manager";
    private static final String PASSWORD = "1234";


    /**
     * Establishes a JDBC connection to the Oracle database.
     * Auto-commit is disabled for manual transaction management.
     *
     * @return Connection object if successful, null otherwise
     */

    Connection connect()
    {
        Connection con=null;
        try
        {
            Class.forName(DRIVER);
            con= DriverManager.getConnection(URL,USERNAME,PASSWORD);
            con.setAutoCommit(false);
            System.out.println("Connection established successfullyy!!!");
        }
        catch(ClassNotFoundException e)
        {
            System.out.println("Oracle jdbc Driver Not found");
            e.printStackTrace();
        }
        catch(SQLException e)
        {
            System.err.println("Error establishing connection.");
            e.printStackTrace();
        }
        return con;
    }

    /**
     * Displays all available rooms from the HotelRoomAvailability table.
     *
     * @param con JDBC Connection
     */

    public void showAvailableRooms(Connection con)
    {
        String sql = "SELECT room_id, room_type, available_rooms, price_per_night FROM HotelRoomAvailability";
        System.out.println("\n Available Rooms in Hotel ");
        System.out.println("------------------------------------------------------");
        System.out.printf("%-10s %-15s %-15s %-15s%n", "ROOM_ID", "ROOM_TYPE", "AVAILABLE", "PRICE");

        try(PreparedStatement ps=con.prepareStatement(sql))
        {
            ResultSet rs=ps.executeQuery();
            boolean isAvailable=false;

            while(rs.next()) {
                isAvailable = true;
                int roomId = rs.getInt("room_id");
                String type = rs.getString("room_type");
                int available = rs.getInt("available_rooms");
                double price = rs.getDouble("price_per_night");

                System.out.printf("%-10d %-15s %-15d %-15.2f%n", roomId, type, available, price);
            }

            if(!isAvailable)
            {
                System.out.println("NO Rooms Available!!!");
            }
        }
        catch (SQLException e)
        {
            System.err.println("Error fetching room details!");
            e.printStackTrace();
        }
        System.out.println("----------------------------------------------------------\n");

    }


    /**
     * Locks a room by reducing available_rooms by 1
     * only if the room is available.
     *
     * @param con    JDBC Connection
     * @param roomId Room ID to lock
     * @return true if room locked successfully, false if no room available
     */

    public boolean lockRoom(Connection con,int roomId)
    {
        String sql="UPDATE HotelRoomAvailability " +
                "SET available_rooms = available_rooms - 1 " +
                "WHERE room_id = ? AND available_rooms > 0";
        try(PreparedStatement ps=con.prepareStatement(sql))
        {
            ps.setInt(1,roomId);

            int rowsEffected=ps.executeUpdate();

            if(rowsEffected>0)
            {
                System.out.println("Room Successfully Locked!!");
                return true;
            }
            else
            {
                System.out.println("Room Not Available");
                return false;
            }
        }
        catch(SQLException e)
        {
            System.err.println("Error in locking room");
            e.printStackTrace();
            return false;
        }
    }

    /**
     * Inserts a new booking record in the Booking table.
     * Booking is initially marked as 'Pending' and 'Unpaid'.
     *
     * @param con        JDBC Connection
     * @param bookingId  Unique booking ID
     * @param roomId     Room ID booked
     * @param customerId Customer ID making the booking
     * @param bookingDate Date of booking
     * @return true if booking inserted successfully, false otherwise
     */

    public boolean insertBooking(Connection con,int bookingId,int roomId,int customerId,String bookingDate)
    {
        String sql="insert into hotelbooking values(?,?,?,'pending','unpaid',?)";
        try(PreparedStatement ps=con.prepareStatement(sql))
        {
            ps.setInt(1,bookingId);
            ps.setInt(2,roomId);
            ps.setInt(3, customerId);
            ps.setString(4, bookingDate);

            int rowsEffected=ps.executeUpdate();

            if(rowsEffected>0)
            {
                System.out.println("Booking Inserted Succesfully!!!");
                return true;
            }
            else
            {
                System.out.println("Failed to insert booking");
                return false;
            }
        }
        catch(SQLException e)
        {
            System.err.println("Error in Inserting Booking");
            e.printStackTrace();
            return false;
        }
    }


    /**
     * Checks payment status and verifies if amount matches the room price.
     *
     * @param con        JDBC Connection
     * @param customerId Customer ID
     * @param roomPrice  Expected room price
     * @return "PAID_CORRECT" if amount matches, otherwise "INVALID_PAYMENT"
     */
    private String verifyPayment(Connection con, int customerId, double roomPrice)
    {
        String sql = "SELECT amount, payment_status FROM payment WHERE customer_id=?";
        try (PreparedStatement ps = con.prepareStatement(sql))
        {
            ps.setInt(1, customerId);
            ResultSet rs = ps.executeQuery();
            if (rs.next())
            {
                double amount = rs.getDouble("amount");
                String status = rs.getString("payment_status");

                if ("PAID".equalsIgnoreCase(status) && amount == roomPrice)
                {
                    return "PAID_CORRECT";
                }
                else
                {
                    System.out.println(" Payment amount mismatch! Expected: " + roomPrice + ", Paid: " + amount);
                    return "INVALID_PAYMENT";
                }
            }
        } catch (SQLException e) {
            e.printStackTrace();
        }
        return "UNPAID";
    }


    /**
     * Processes a hotel booking transaction:
     * 1. Locks the room
     * 2. Creates a savepoint
     * 3. Inserts booking
     * 4. Checks payment status
     * 5. Commits or rolls back transaction
     *
     * @param con         JDBC Connection
     * @param bookingId   Booking ID
     * @param roomId      Room ID
     * @param customerId  Customer ID
     * @param bookingDate Booking date
     */

    public void processBooking(Connection con,int bookingId,int roomId,int customerId,String bookingDate)
    {
        try
        {

            Savepoint sp=con.setSavepoint("RoomLocked");
            boolean roomLocked=lockRoom(con,roomId);

            if(!roomLocked)
            {
                System.out.println("Cannot proceed.. Room not available!!!");
                return;
            }


            System.out.println("Savepoint 'RoomLocked' Created ");

            boolean bookingInserted=insertBooking(con, bookingId, roomId, customerId, bookingDate);

            if(!bookingInserted)
            {
                System.out.println("Booking not inserted .... Rolling Back");
                con.rollback(sp);
                return;
            }

            double roomPrice = getRoomPrice(con, roomId);
            String paymentStatus = verifyPayment(con, customerId, roomPrice);

            if("PAID_CORRECT".equalsIgnoreCase(paymentStatus))
            {
                updateBookingStatus(con, bookingId, "CONFIRMED", "PAID");
                con.commit();
                System.out.println("Booking confirmed and transaction successful!!!");
            }
            else if("INVALID_PAYMENT".equalsIgnoreCase(paymentStatus))
            {
                con.rollback(sp);
                System.out.println("Payment amount mismatch... Rolling back to savepoint");
            }
            else
            {
                con.rollback(sp);
                System.out.println("Payment not done... Rolling back to savepoint");
            }
        }
        catch (SQLException e)
        {
            System.err.println("Error during booking transaction. Rolling back...");
            try
            {
                con.rollback();
            }
            catch (SQLException ex)
            {
                ex.printStackTrace();
            }
            e.printStackTrace();
        }

    }

    /**
     * Retrieves the price of a specific room.
     *
     * @param con    JDBC Connection
     * @param roomId Room ID
     * @return Price of the room
     */

    public double getRoomPrice(Connection con,int roomId)
    {
        String sql = "SELECT price_per_night FROM HotelRoomAvailability WHERE room_id = ?";
        try(PreparedStatement ps=con.prepareStatement(sql))
        {
            ps.setInt(1,roomId);
            ResultSet rs=ps.executeQuery();

            if(rs.next())
            {
                return rs.getDouble(1);
            }
        }
        catch (SQLException e)
        {
            e.printStackTrace();
        }
        return 0.0;
    }

    /**
     * Checks the payment status of a customer.
     *
     * @param con        JDBC Connection
     * @param customerId Customer ID
     * @return "PAID" or "UNPAID"
     */

    private String getPaymentStatus(Connection con,int customerId)
    {
        String sql="select PAYMENT_STATUS from payment where customer_id=?";
        try(PreparedStatement ps=con.prepareStatement(sql))
        {
            ps.setInt(1,customerId);
            ResultSet rs=ps.executeQuery();
            if(rs.next())
            {
                return rs.getString(1);
            }
        }
        catch (SQLException e)
        {
            e.printStackTrace();
        }
        return "UNPAID";
    }

    /**
     * Updates the booking status after successful payment.
     *
     * @param con        JDBC Connection
     * @param bookingId  Booking ID
     * @param status     Booking status (CONFIRMED/PENDING)
     * @param payment    Payment status (PAID/UNPAID)
     */

    public void updateBookingStatus(Connection con,int bookingId,String status,String payment)
    {
        String sql="update hotelbooking set status = ?, payment_status = ? WHERE booking_id = ?";
        try(PreparedStatement ps=con.prepareStatement(sql))
        {
            ps.setString(1,status);
            ps.setString(2,payment);
            ps.setInt(3,bookingId);
            ps.executeUpdate();
            System.out.println("Booking status updated to " + status + " and payment to " + payment);
        }
        catch (SQLException e)
        {
            e.printStackTrace();
        }
    }
}