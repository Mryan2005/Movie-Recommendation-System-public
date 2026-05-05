package top.movie.recommendation.adminmoduel;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;
import top.movie.recommendation.adminmoduel.service.AdminService;

import java.util.Scanner;

@SpringBootApplication(scanBasePackages = {"top.movie.recommendation"})
public class AdminModuelApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminModuelApplication.class, args);
    }
    
    @Bean
    public ApplicationRunner hybridRunner(ApplicationContext context) {
        return args -> {
            AdminService adminService = context.getBean(AdminService.class);
            adminService.getAvailableRoles();
            if (args.containsOption("setup-admin")) {
                Scanner scanner = new Scanner(System.in);
                System.out.println("====== Administrator Setup CLI ======");
                System.out.print("Enter super admin username: ");
                String username = scanner.nextLine().trim();
                System.out.print("Enter super admin password: ");
                String password = scanner.nextLine().trim();
                System.out.print("Enter super admin email: ");
                String email = scanner.nextLine().trim();

                boolean success = adminService.registerSuperAdmin(username, password, email);
                
                if (success) {
                    System.out.println("Super admin account [" + username + "] created successfully.");
                } else {
                    System.out.println("Failed to create admin. Username might already exist.");
                }
            } else {
                System.out.println("Web server is running. To setup super admin, run with --setup-admin argument.");
            }
        };
    }
}
