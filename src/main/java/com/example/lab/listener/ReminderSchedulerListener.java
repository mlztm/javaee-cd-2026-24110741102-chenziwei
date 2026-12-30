package com.example.lab.listener;

import com.example.lab.service.ReminderService;

import javax.servlet.ServletContextEvent;
import javax.servlet.ServletContextListener;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ThreadFactory;
import java.util.concurrent.TimeUnit;

/**
 * 到期扫描定时任务（FR-21）。
 *
 * 启动后延迟数秒执行一次，此后按固定间隔（默认 10 分钟）重复：
 * 把「借用中且已过应还日期」的申请自动标记为 OVERDUE，并为即将到期（2 天内）与刚逾期的申请生成站内提醒。
 *
 * 取舍：
 *   - 用 JDK 自带的 ScheduledExecutorService（单线程、守护线程），不引入 Quartz 等调度框架——只有一个任务，
 *     引入框架反而增加部署与理解成本；
 *   - 扫描逻辑全部放在 ReminderService，监听器只负责「何时跑、跑失败怎么办」；
 *     数据库暂时不可用时只记录错误、不中断调度线程，下个周期自动重试（与启动自检的降级启动策略一致）；
 *   - 每个应用实例都会跑自己的调度，重复执行依靠 SQL 前置状态条件与提醒唯一键保证幂等，多实例部署的取舍见架构文档 TD-11。
 *
 * 可用 JVM 系统属性覆盖：lab.reminder.enabled=false 关闭；lab.reminder.interval.minutes / lab.reminder.initial-delay.seconds。
 */
public class ReminderSchedulerListener implements ServletContextListener {

    private static final boolean DEFAULT_ENABLED = true;
    private static final int DEFAULT_INTERVAL_MINUTES = 10;
    private static final int DEFAULT_INITIAL_DELAY_SECONDS = 5;

    private ScheduledExecutorService executor;

    @Override
    public void contextInitialized(ServletContextEvent sce) {
        boolean enabled = Boolean.parseBoolean(System.getProperty("lab.reminder.enabled", String.valueOf(DEFAULT_ENABLED)));
        if (!enabled) {
            System.out.println("[ReminderScheduler] 已通过 lab.reminder.enabled=false 关闭到期扫描");
            return;
        }
        final int intervalMinutes = positiveInt("lab.reminder.interval.minutes", DEFAULT_INTERVAL_MINUTES);
        final int initialDelaySeconds = positiveInt("lab.reminder.initial-delay.seconds", DEFAULT_INITIAL_DELAY_SECONDS);

        executor = Executors.newSingleThreadScheduledExecutor(new ThreadFactory() {
            @Override
            public Thread newThread(Runnable r) {
                Thread t = new Thread(r, "lab-reminder-scheduler");
                t.setDaemon(true);
                return t;
            }
        });
        executor.scheduleWithFixedDelay(new Runnable() {
            @Override
            public void run() {
                // shutdownNow() 会中断工作线程：已被中断时直接跳过本轮，不再启动新的扫描
                if (Thread.currentThread().isInterrupted()) {
                    System.out.println("[ReminderScheduler] 线程已中断，跳过本次到期扫描");
                    return;
                }
                try {
                    ReminderService.SweepResult result = new ReminderService().sweep();
                    System.out.println("[ReminderScheduler] 到期扫描完成：新标记逾期 " + result.getOverdueMarked()
                            + " 条，新生成到期前提醒 " + result.getDueSoonCreated() + " 条");
                } catch (Throwable e) {
                    // 中断是停止信号而不是普通失败：恢复中断标记并终止后续调度，
                    // 避免 shutdownNow() 之后仍按周期继续跑（sweep() 未声明受检的 InterruptedException，
                    // 中断可能以 InterruptedException 或 SQLException 伴随中断标记的形式出现，故统一在此判定）
                    if (e instanceof InterruptedException || Thread.currentThread().isInterrupted()) {
                        Thread.currentThread().interrupt();
                        System.out.println("[ReminderScheduler] 到期扫描被中断，任务退出");
                        if (executor != null) {
                            executor.shutdown();
                        }
                        return;
                    }
                    // 数据库暂不可用等异常不能杀死调度线程，等待下一个周期重试
                    System.err.println("[ReminderScheduler] 到期扫描失败，将在下个周期重试：" + e);
                }
            }
        }, initialDelaySeconds, TimeUnit.MINUTES.toSeconds(intervalMinutes), TimeUnit.SECONDS);
        System.out.println("[ReminderScheduler] 已启动：首次延迟 " + initialDelaySeconds + " 秒，此后每 "
                + intervalMinutes + " 分钟扫描一次");
    }

    @Override
    public void contextDestroyed(ServletContextEvent sce) {
        if (executor != null) {
            executor.shutdownNow();
            try {
                if (!executor.awaitTermination(3, TimeUnit.SECONDS)) {
                    System.out.println("[ReminderScheduler] 等待扫描线程结束超时，容器继续关闭");
                }
            } catch (InterruptedException e) {
                // 容器销毁线程被中断：恢复中断标记后尽快返回
                Thread.currentThread().interrupt();
            }
            System.out.println("[ReminderScheduler] 已停止");
        }
    }

    private int positiveInt(String property, int defaultValue) {
        try {
            String raw = System.getProperty(property);
            if (raw == null || raw.trim().isEmpty()) {
                return defaultValue;
            }
            int v = Integer.parseInt(raw.trim());
            return v > 0 ? v : defaultValue;
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
