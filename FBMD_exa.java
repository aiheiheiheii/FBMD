import java.util.*;
import java.util.stream.Collectors;

/**
 * 可运行的“垂域模型发现-覆盖计数”演示
 *
 * 复现设定：
 * - 任务（6）：AD×2、OD×2、OCR×2；各自阈值与可达基站集合
 * - 基站（5）：e1,e2,e3,e4,e5（只作为ID使用）
 * - 模型（9）：AD×3、OD×3、OCR×3（性能与成本）
 * - 三套部署方案（A/B/C）：
 *     A：最小覆盖=2，成本≤100
 *     B：最小覆盖=3，成本≤130
 *     C：最小覆盖=2，成本≤90
 *
 * 规则：
 * - 若模型部署在任务可达的基站，且模型对应功能的性能 ≥ 任务阈值，则计为对该任务“1次覆盖”
 * - 统计每个任务被覆盖的数量、方案最小覆盖、总覆盖、平均覆盖
 */
public class ModelDiscoveryDemo {

    // 统一的功能枚举
    enum Func {
        AD, OD, OCR
    }

    // 任务定义
    static class Task {
        final String id;
        final Func func;
        final double threshold; // AD/OCR=F1阈值；OD=mAP阈值
        final Set<String> reachableEdges; // 可达基站ID集合

        Task(String id, Func func, double threshold, Set<String> reachableEdges) {
            this.id = id;
            this.func = func;
            this.threshold = threshold;
            this.reachableEdges = reachableEdges;
        }

        @Override public String toString() {
            return id + "(" + func + ", thr=" + threshold + ", R=" + reachableEdges + ")";
        }
    }

    // 模型定义：可以支持多功能（本例每个模型只支持一种功能，但结构支持多功能扩展）
    static class Model {
        final String id;
        final Map<Func, Double> perfByFunc = new EnumMap<>(Func.class); // 各功能上的性能
        final int cost;

        Model(String id, int cost) {
            this.id = id;
            this.cost = cost;
        }

        Model addPerf(Func f, double score) {
            perfByFunc.put(f, score);
            return this;
        }

        boolean supports(Func f) {
            return perfByFunc.containsKey(f);
        }

        double perf(Func f) {
            return perfByFunc.getOrDefault(f, Double.NaN);
        }

        @Override public String toString() {
            String perfStr = perfByFunc.entrySet().stream()
                    .map(e -> e.getKey() + "=" + e.getValue())
                    .collect(Collectors.joining(", "));
            return id + "{" + perfStr + ", c=" + cost + "}";
        }
    }

    // 部署项：某个模型部署在某个基站
    static class Deployment {
        final Model model;
        final String edgeId;

        Deployment(Model model, String edgeId) {
            this.model = model;
            this.edgeId = edgeId;
        }

        @Override public String toString() {
            return model.id + "@" + edgeId;
        }
    }

    // 方案：名称、预算、部署集合
    static class Plan {
        final String name;
        final int budget;
        final List<Deployment> deployments;

        Plan(String name, int budget, List<Deployment> deployments) {
            this.name = name;
            this.budget = budget;
            this.deployments = deployments;
        }
    }

    // 方案评估输出
    static class PlanResult {
        final Plan plan;
        final Map<Task, Integer> coverageCounts;                 // 每任务覆盖数
        final Map<Task, List<Deployment>> coverageExplain;       // 每任务具体覆盖的部署
        final int totalCoverage;                                  // 覆盖总量
        final double avgCoverage;                                 // 平均覆盖
        final int minCoverage;                                    // 最小覆盖
        final int totalCost;                                      // 成本
        final int k;                                              // 选用模型数
        final boolean withinBudget;                               // 是否满足预算

        PlanResult(Plan plan,
                   Map<Task, Integer> coverageCounts,
                   Map<Task, List<Deployment>> coverageExplain,
                   int totalCoverage, double avgCoverage, int minCoverage,
                   int totalCost, int k, boolean withinBudget) {
            this.plan = plan;
            this.coverageCounts = coverageCounts;
            this.coverageExplain = coverageExplain;
            this.totalCoverage = totalCoverage;
            this.avgCoverage = avgCoverage;
            this.minCoverage = minCoverage;
            this.totalCost = totalCost;
            this.k = k;
            this.withinBudget = withinBudget;
        }
    }

    // ====== 构造数据 ======

    static List<Task> buildTasks() {
        // 任务可达集合（与我们讨论一致）
        return Arrays.asList(
            new Task("t1", Func.AD,  93, set("e1","e2","e5")),
            new Task("t2", Func.AD,  92, set("e1","e2","e4","e5")),
            new Task("t3", Func.OD,  89, set("e2","e3","e5")),
            new Task("t4", Func.OD,  89, set("e2","e3","e5")),
            new Task("t5", Func.OCR, 92, set("e3","e4","e5")),
            new Task("t6", Func.OCR, 92, set("e3","e4","e5"))
        );
    }

    static Map<String, Model> buildModels() {
        // 9 个模型（ID->模型），性能/成本与我们讨论一致
        Map<String, Model> M = new LinkedHashMap<>();
        M.put("s1", new Model("s1", 18).addPerf(Func.AD, 96));
        M.put("s2", new Model("s2", 16).addPerf(Func.AD, 95));
        M.put("s3", new Model("s3", 12).addPerf(Func.AD, 93));
        M.put("s4", new Model("s4", 18).addPerf(Func.OD, 93));
        M.put("s5", new Model("s5", 14).addPerf(Func.OD, 91));
        M.put("s6", new Model("s6", 10).addPerf(Func.OD, 89));
        M.put("s7", new Model("s7", 16).addPerf(Func.OCR,95));
        M.put("s8", new Model("s8", 13).addPerf(Func.OCR,93));
        M.put("s9", new Model("s9", 11).addPerf(Func.OCR,92));
        return M;
    }

    static Plan buildPlanA(Map<String, Model> M) {
        // 方案A：预算100，最小覆盖=2
        List<Deployment> deps = Arrays.asList(
            new Deployment(M.get("s1"), "e1"),
            new Deployment(M.get("s2"), "e5"),
            new Deployment(M.get("s4"), "e5"),
            new Deployment(M.get("s5"), "e2"),
            new Deployment(M.get("s7"), "e3"),
            new Deployment(M.get("s8"), "e5")
        );
        return new Plan("Plan A (min cov=2, budget=100)", 100, deps);
    }

    static Plan buildPlanB(Map<String, Model> M) {
        // 方案B：预算130，最小覆盖=3（每类3个模型全上）
        List<Deployment> deps = Arrays.asList(
            new Deployment(M.get("s1"), "e1"),
            new Deployment(M.get("s2"), "e2"),
            new Deployment(M.get("s3"), "e5"),
            new Deployment(M.get("s4"), "e5"),
            new Deployment(M.get("s5"), "e2"),
            new Deployment(M.get("s6"), "e3"),
            new Deployment(M.get("s7"), "e3"),
            new Deployment(M.get("s8"), "e5"),
            new Deployment(M.get("s9"), "e4")
        );
        return new Plan("Plan B (min cov=3, budget=130)", 130, deps);
    }

    static Plan buildPlanC(Map<String, Model> M) {
        // 方案C：预算90，最小覆盖=2（降本替换）
        List<Deployment> deps = Arrays.asList(
            new Deployment(M.get("s1"), "e1"),
            new Deployment(M.get("s3"), "e5"),
            new Deployment(M.get("s4"), "e5"),
            new Deployment(M.get("s6"), "e3"),
            new Deployment(M.get("s7"), "e3"),
            new Deployment(M.get("s9"), "e4")
        );
        return new Plan("Plan C (min cov=2, budget=90)", 90, deps);
    }

    // ====== 评估逻辑 ======

    static PlanResult evaluate(List<Task> tasks, Plan plan) {
        int totalCost = plan.deployments.stream().mapToInt(d -> d.model.cost).sum();
        int k = plan.deployments.size();

        Map<Task, Integer> counts = new LinkedHashMap<>();
        Map<Task, List<Deployment>> explain = new LinkedHashMap<>();

        for (Task t : tasks) {
            List<Deployment> covers = plan.deployments.stream()
                .filter(d -> d.model.supports(t.func))
                .filter(d -> d.model.perf(t.func) >= t.threshold)
                .filter(d -> t.reachableEdges.contains(d.edgeId))
                .collect(Collectors.toList());

            counts.put(t, covers.size());
            explain.put(t, covers);
        }

        int totalCoverage = counts.values().stream().mapToInt(Integer::intValue).sum();
        double avgCoverage = counts.values().stream().mapToInt(Integer::intValue).average().orElse(0.0);
        int minCoverage = counts.values().stream().mapToInt(Integer::intValue).min().orElse(0);

        boolean withinBudget = totalCost <= plan.budget;

        return new PlanResult(plan, counts, explain, totalCoverage, avgCoverage,
                minCoverage, totalCost, k, withinBudget);
    }

    static void printPlanResult(PlanResult r) {
        System.out.println("==================================================");
        System.out.println(r.plan.name);
        System.out.println("Deployments (k=" + r.k + "): " +
                r.plan.deployments.stream().map(Deployment::toString).collect(Collectors.joining(", ")));
        System.out.println("Total Cost = " + r.totalCost + " (Budget " + r.plan.budget + ") -> " +
                (r.withinBudget ? "WITHIN budget" : "EXCEEDS budget"));
        System.out.println();

        System.out.println("Per-Task Coverage:");
        for (Map.Entry<Task, Integer> e : r.coverageCounts.entrySet()) {
            Task t = e.getKey();
            int cnt = e.getValue();
            String info = r.coverageExplain.get(t).stream().map(Deployment::toString).collect(Collectors.joining(", "));
            System.out.printf("  %-2s %-4s thr=%-5.1f  reachable=%-15s  => coverage=%d  { %s }%n",
                    t.id, t.func, t.threshold, t.reachableEdges, cnt, info);
        }
        System.out.println();

        System.out.printf("Summary: min=%d, total=%d, avg=%.2f%n",
                r.minCoverage, r.totalCoverage, r.avgCoverage);
        System.out.println("==================================================\n");
    }

    // ====== 工具方法 ======

    @SafeVarargs
    static <T> Set<T> set(T... xs) {
        return new LinkedHashSet<>(Arrays.asList(xs));
    }

    // ====== Main ======

    public static void main(String[] args) {
        List<Task> tasks = buildTasks();
        Map<String, Model> models = buildModels();

        Plan planA = buildPlanA(models);
        Plan planB = buildPlanB(models);
        Plan planC = buildPlanC(models);

        PlanResult rA = evaluate(tasks, planA);
        PlanResult rB = evaluate(tasks, planB);
        PlanResult rC = evaluate(tasks, planC);

        printPlanResult(rA);
        printPlanResult(rB);
        printPlanResult(rC);
    }
}
