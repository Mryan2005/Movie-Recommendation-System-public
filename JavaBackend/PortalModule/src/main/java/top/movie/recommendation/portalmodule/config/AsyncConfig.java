package top.movie.recommendation.portalmodule.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableAsync;

/**
 * 启用 Spring 异步任务支持。
 */
@Configuration
@EnableAsync
public class AsyncConfig {
}
