package top.movie.recommendation.adminmoduel;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.ApplicationContext;
import org.springframework.context.annotation.Bean;

import java.util.Scanner;

@SpringBootApplication(scanBasePackages = {"top.movie.recommendation"})
public class AdminModuelApplication {

    public static void main(String[] args) {
        SpringApplication.run(AdminModuelApplication.class, args);
    }

    /**
     * 风的十字路口：根据暗号决定是否开启 CLI 互动
     */
    @Bean
    public ApplicationRunner hybridRunner(ApplicationContext context) {
        return (ApplicationArguments args) -> {

            // 检查风中是否传来了 "--setup-admin" 这个暗号
            if (args.containsOption("setup-admin")) {

                System.out.println("\n🍃 欢迎来到隐藏的星空营地 🍃");
                System.out.println("酒馆的 Web 大门已经在后台敞开，现在让我们悄悄完成管理员的��约吧。");

                Scanner scanner = new Scanner(System.in);

                System.out.print("👤 请输入新的管理员名字: ");
                String username = scanner.nextLine();

                System.out.print("🔑 请输入新的通行口令: ");
                String password = scanner.nextLine();

                System.out.println("\n✨ 契约已成！[" + username + "] 已经被风铭记。");
                // 在这里调用你的 Service 把密码存进数据库~

                // 互动结束后，Web 酒馆依然会继续营业哦！
                System.out.println("🎵 CLI 设置完毕，你可以继续通过网页访问酒馆啦。\n");

            } else {
                // 如果没有带暗号，就安静地做个 Web 服务器
                System.out.println("🎵 风轻云淡，Web 酒馆正常营业中... (若需设置管理员，请在启动时添加 --setup-admin 参数)");
            }
        };
    }
}