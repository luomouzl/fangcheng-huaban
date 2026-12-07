# 默认 ViewModel 工厂通过 Application 构造函数创建这三个状态持有者。
-keepclassmembers class com.funcgraph.app.** extends androidx.lifecycle.AndroidViewModel {
    public <init>(android.app.Application);
}
