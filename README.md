# Clojure 記憶體限制與檔案處理學習專案

這是一個專門用於學習 Clojure 記憶體管理和檔案處理技術的實戰專案。透過多個範例和練習，幫助開發者理解如何在有限記憶體環境下處理大型資料。

## 專案介紹

本專案展示了：
- Clojure 中的惰性求值（Lazy Evaluation）概念
- 串流處理 vs 批次處理的記憶體使用差異
- 檔案讀取的不同方式及其記憶體影響
- NIO Buffer 處理和中文字符編碼問題
- 非同步處理和 core.async 應用
- 底層 I/O 模型：同步/非同步、阻塞/非阻塞
- Zero Copy 技術與記憶體優化策略
- 高效能串流處理與並發技術
- JVM 記憶體管理與效能調優

## 練習順序

### 基礎必修（Core）
建議按照以下順序進行學習：

#### 1. `core.clj` - 惰性求值與記憶體管理核心概念
- **學習重點**：理解 lazy sequences 的重要性
- **關鍵函數**：
  - `process-large-file-reduce-correct-v2` - 正確的 reduce 用法
  - `process-large-file-transducer` - 使用 transducers 提升效能
  - `process-large-file-oom-v1/v2/v4` - 會造成 OOM 的錯誤示範
- **記憶體配置**：使用 `-Xmx65m` 測試記憶體限制

#### 2. `process_file.clj` - 基本檔案處理方式
- **學習重點**：不同檔案讀取方式的比較
- **關鍵函數**：
  - `read-entire-file` - slurp 全檔案讀取
  - `read-file-with-buffer` - Buffer 分段讀取
  - `read-file-line-by-line` - 逐行處理

### 進階選修（Advanced）
基礎概念理解後，可進行進階練習：

#### 3. `process_file_more.clj` - 進階串流處理技術
- **學習重點**：複雜的串流處理模式
- **關鍵技術**：
  - `reduce-file-streaming` - 串流 reduce 操作
  - `transform-file-streaming` - Transducers 應用
  - `async-file-processing` - 非同步檔案處理
  - `process-file-with-early-termination` - 條件式早期終止

#### 4. `nio_buffer_demo.clj` - NIO 與字符編碼處理
- **學習重點**：底層 NIO 操作和中文字符處理
- **核心技術**：
  - CharsetDecoder 使用
  - 不完整字符的正確處理
  - Buffer 管理策略

## 練習後重要概念

### 1. 惰性求值（Lazy Evaluation）
- **概念**：Clojure 的 sequences 大多是惰性的，只在需要時才計算
- **實際應用**：`line-seq`, `map`, `filter` 都是惰性的
- **陷阱**：`doall`, `vec`, `into` 等會強制求值，破壞惰性特性

### 2. 記憶體友善的處理模式
- **串流處理**：使用 `reduce`, `doseq` 處理大資料
- **避免收集**：不使用 `group-by`, `sort` 等需要完整資料的函數
- **Transducers**：提供更高效的資料轉換管道

### 3. 檔案處理最佳實務
- **with-open**：確保資源正確釋放
- **BufferedInputStream**：提升 I/O 效能
- **分段處理**：避免一次載入過大資料

### 4. 錯誤記憶體使用模式
根據程式碼中的實際範例：
- **reduce 不帶初始值**：`(reduce + numbers)` 會載入整個序列到記憶體
- **apply 函數誤用**：`(apply + ...)` 會先收集所有資料再處理
- **強制求值函數**：`vec`, `doall`, `into` 等會破壞惰性特性
- **需要完整資料的操作**：`group-by`, `sort` 等必須讀取全部資料
- **slurp 大檔案**：一次性讀取整個檔案內容

### 5. Java I/O 技術發展歷史
#### Java I/O (JDK 1.0, 1996)
- **設計理念**：基於串流（Stream）的同步阻塞 I/O
- **核心類別**：`InputStream`, `OutputStream`, `Reader`, `Writer`
- **特點**：
  - 簡單易用，適合初學者
  - 一個執行緒處理一個連線
  - 阻塞式 I/O，效能受限
- **適用場景**：小型應用、檔案處理、簡單網路通訊
- **問題**：
  ```java
  // 傳統 I/O - 每次 read 都可能阻塞
  FileInputStream fis = new FileInputStream("file.txt");
  byte[] buffer = new byte[1024];
  int bytesRead = fis.read(buffer); // 阻塞直到資料可用
  ```

#### Java NIO (JDK 1.4, 2002)
- **全名**：New I/O（後來被稱為 Non-blocking I/O）
- **設計理念**：基於通道（Channel）和緩衝區（Buffer）的非阻塞 I/O
- **核心概念**：
  - **Channel**：雙向資料通道（vs Stream 的單向）
  - **Buffer**：資料容器，支援讀寫模式切換
  - **Selector**：多路復用器，一個執行緒管理多個連線
- **關鍵改進**：
  - 非阻塞 I/O 操作
  - 記憶體映射檔案（MappedByteBuffer）
  - 字符集編解碼器（Charset）
- **程式碼範例**：
  ```java
  // NIO - 非阻塞讀取
  FileChannel channel = FileChannel.open(Paths.get("file.txt"));
  ByteBuffer buffer = ByteBuffer.allocate(1024);
  int bytesRead = channel.read(buffer); // 立即返回，可能為 0
  ```

#### Java NIO.2 (JDK 1.7, 2011)
- **全名**：New I/O 2 或 More New I/O
- **設計理念**：進一步改善 NIO，增加非同步 I/O 支援
- **核心功能**：
  - **Path API**：更靈活的檔案路徑操作
  - **Files 工具類**：豐富的檔案操作方法
  - **AsynchronousFileChannel**：真正的非同步檔案 I/O
  - **WatchService**：檔案系統監控
- **非同步 I/O 模型**：
  - **Future 模式**：非同步操作返回 Future 物件
  - **回調模式**：使用 CompletionHandler 處理完成事件
- **程式碼範例**：
  ```java
  // NIO.2 - 非同步讀取
  AsynchronousFileChannel fileChannel = AsynchronousFileChannel.open(
      Paths.get("file.txt"), StandardOpenOption.READ);

  ByteBuffer buffer = ByteBuffer.allocate(1024);
  Future<Integer> operation = fileChannel.read(buffer, 0);
  // 可以做其他工作，稍後檢查結果
  Integer bytesRead = operation.get();
  ```

#### 三代技術比較

| 特性 | Java I/O | Java NIO | Java NIO.2 |
|------|----------|----------|------------|
| **發布版本** | JDK 1.0 (1996) | JDK 1.4 (2002) | JDK 1.7 (2011) |
| **I/O 模型** | 同步阻塞 | 同步非阻塞 | 非同步非阻塞 |
| **核心抽象** | Stream | Channel + Buffer | Path + AsynchronousChannel |
| **併發模型** | 一執行緒一連線 | 一執行緒多連線 | 事件驅動 |
| **記憶體拷貝** | 多次拷貝 | 減少拷貝 | Zero Copy 支援 |
| **檔案操作** | 基本功能 | 記憶體映射 | 豐富 API + 監控 |
| **學習曲線** | 簡單 | 中等 | 複雜 |
| **效能** | 低 | 中高 | 高 |

#### NIO 進階概念
- **ByteBuffer 管理**：flip, clear, compact 操作
- **字符編碼處理**：處理 UTF-8 多字節字符
- **不完整字符處理**：跨 buffer 邊界的字符處理

#### 在 Clojure 中的應用與記憶體特性

```clojure
;; Java I/O 風格 - 同步阻塞，適合小檔案
(with-open [reader (io/reader "file.txt")]
  (doseq [line (line-seq reader)]  ; 惰性串流處理
    (process-line line)))

;; Java NIO 風格 - 同步非阻塞，精細控制
(with-open [channel (FileChannel/open path READ)]
  (let [buffer (ByteBuffer/allocate 1024)]
    (loop []
      (let [bytes-read (.read channel buffer)]
        (when (> bytes-read 0)
          (.flip buffer)
          (process-buffer buffer)  ; 處理 buffer 內容
          (.clear buffer)
          (recur))))))

;; Java NIO.2 風格 - 非同步，現代化 streaming API
;; 使用 Files.lines() 進行串流處理
(with-open [stream (Files/lines (Paths/get "file.txt"))]
  (.forEach stream
    (reify java.util.function.Consumer
      (accept [this line] (process-line line)))))

;; 或使用 AsynchronousFileChannel 進行真正非同步處理
(let [channel (AsynchronousFileChannel/open
               (Paths/get "file.txt")
               (into-array [StandardOpenOption/READ]))
      buffer (ByteBuffer/allocate 1024)
      callback (reify CompletionHandler
                 (completed [this result attachment]
                   (println "讀取完成:" result "字節"))
                 (failed [this exc attachment]
                   (println "讀取失敗:" (.getMessage exc))))]
  (.read channel buffer 0 nil callback))
```

#### 三代技術在 Clojure 中的實際差異

| 特性維度 | Java I/O | Java NIO | Java NIO.2 |
|---------|----------|----------|------------|
| **Clojure 整合性** | 完美 | 良好 | 需要 Interop |
| **惰性支援** | 原生支援 | 需手動實現 | 需手動實現 |
| **記憶體控制** | 依賴 JVM | 精細控制 | 精細控制 |
| **錯誤處理** | 簡單 Exception | 需檢查狀態 | CompletionHandler |
| **程式碼複雜度** | 低 | 中 | 高 |

**記憶體使用模式差異**：

1. **Java I/O 在 Clojure 中**：
   ```clojure
   ;; 優勢：完美的惰性支援
   (with-open [reader (io/reader "huge-file.txt")]
     (take 10 (line-seq reader)))  ; 只讀前10行，記憶體使用最小

   ;; 陷阱：容易意外載入全部資料
   (with-open [reader (io/reader "huge-file.txt")]
     (doall (line-seq reader)))    ; 破壞惰性，載入全部到記憶體
   ```

2. **Java NIO 在 Clojure 中**：
   ```clojure
   ;; 優勢：固定記憶體使用，不依賴檔案大小
   (defn read-with-fixed-memory [file-path buffer-size]
     (with-open [channel (FileChannel/open (Paths/get file-path)
                                          (into-array [StandardOpenOption/READ]))]
       (let [buffer (ByteBuffer/allocate buffer-size)]
         (loop [total-bytes 0]
           (let [bytes-read (.read channel buffer)]
             (if (> bytes-read 0)
               (do
                 (.flip buffer)
                 (process-buffer buffer)  ; 處理固定大小的 buffer
                 (.clear buffer)
                 (recur (+ total-bytes bytes-read)))
               total-bytes))))))

   ;; 記憶體使用：永遠 <= buffer-size，與檔案大小無關
   ```

3. **Java NIO.2 在 Clojure 中**：
   ```clojure
   ;; 優勢：現代化 API，更好的效能
   (defn async-process-file [file-path callback]
     (let [path (Paths/get file-path (into-array String []))]
       ;; 使用 Files.lines() 獲得惰性 Stream
       (with-open [stream (Files/lines path StandardCharsets/UTF_8)]
         (.parallel stream)  ; 可以並行處理
         (.forEach stream (reify java.util.function.Consumer
                           (accept [this line]
                             (callback line)))))))

   ;; 記憶體使用：類似 I/O 惰性，但有更好的並行支援
   ```

**選擇建議**：
- **小於 100MB 檔案**：使用 Java I/O + `line-seq`
- **100MB-1GB 檔案**：使用 Java NIO + 固定 buffer
- **大於 1GB 檔案**：使用 Java NIO.2 + 並行處理
- **高併發場景**：使用 Java NIO.2 + AsynchronousFileChannel

### 7. I/O 模型與並發處理
#### 同步 vs 非同步（Sync vs Async）
- **同步 I/O**：執行緒必須等待 I/O 操作完成才能繼續
  - 範例：`(slurp "file.txt")` - 執行緒被阻塞直到整個檔案讀取完成
  - 適用：小檔案、簡單操作
- **非同步 I/O**：執行緒不等待 I/O 完成，可以處理其他任務
  - 範例：`core.async` channels - 檔案讀取在背景進行，主執行緒可處理其他工作
  - 適用：大檔案、高併發場景

#### 阻塞 vs 非阻塞（Blocking vs Non-blocking）
- **阻塞 I/O**：當資料未準備好時，執行緒會被暫停
  - 範例：`(.read inputstream buffer)` - 如果沒有資料可讀，執行緒會等待
  - 特點：簡單但可能造成執行緒資源浪費
- **非阻塞 I/O**：立即返回結果，不管資料是否準備好
  - 範例：NIO `FileChannel` 配合 `Selector` - 可以同時監控多個檔案
  - 特點：複雜但能提高系統整體吞吐量

#### 實際應用組合
1. **同步阻塞**：傳統檔案讀取 `(io/reader)`
2. **同步非阻塞**：NIO `FileChannel` 單執行緒輪詢
3. **非同步阻塞**：多執行緒 + 阻塞 I/O（很少使用）
4. **非同步非阻塞**：NIO2 `AsynchronousFileChannel` + CompletionHandler

### 8. Zero Copy 技術與記憶體優化
#### Zero Copy 概念
- **定義**：資料在系統間傳輸時，避免不必要的記憶體拷貝
- **傳統方式問題**：
  ```
  磁碟 -> 核心緩衝區 -> 用戶空間緩衝區 -> 核心 socket 緩衝區 -> 網路
  ```
  需要 4 次拷貝和 2 次系統呼叫

#### Zero Copy 實現方式
1. **mmap（Memory Mapping）**
   - 將檔案直接映射到記憶體地址空間
   - 避免用戶空間和核心空間的資料拷貝
   - 適用：大檔案隨機存取

2. **sendfile 系統呼叫**
   - 直接在核心空間內傳輸資料
   - 避免核心到用戶空間的拷貝
   - 適用：檔案到網路的傳輸

3. **Direct ByteBuffer**
   - JVM 中的 off-heap 記憶體分配
   - 減少 JVM 堆記憶體壓力
   - 範例：`ByteBuffer.allocateDirect()`

#### 在 Clojure 中的應用
```clojure
;; 使用 NIO MappedByteBuffer 實現類似 zero-copy
(with-open [channel (FileChannel/open path READ)]
  (let [mapped-buffer (.map channel MapMode/READ_ONLY 0 (.size channel))]
    ;; 直接存取檔案內容，無需額外拷貝
    ))
```

### 9. 高效能串流處理技術
#### Pipeline 處理模式
- **概念**：將資料處理分解為多個階段，每個階段並行處理
- **Clojure 實現**：使用 `core.async` pipeline
- **優勢**：提高 CPU 利用率，降低延遲

#### Backpressure 處理
- **問題**：生產者速度超過消費者，導致記憶體積壓
- **解決方案**：
  - 有界隊列（Bounded Queues）
  - 流量控制機制
  - 動態調整處理速度

#### 批次處理優化
- **微批次（Micro-batching）**：將單個元素聚合成小批次處理
- **優勢**：減少函數呼叫開銷，提高吞吐量
- **實現**：使用 `partition-all` 或自定義 transducer

### 10. 記憶體分配策略
#### 堆內 vs 堆外記憶體
- **堆內記憶體（On-heap）**：JVM 管理，受 GC 影響
- **堆外記憶體（Off-heap）**：直接記憶體分配，避免 GC 壓力
- **應用**：大型 buffer、快取系統

#### 記憶體池化技術
- **概念**：重複使用記憶體對象，避免頻繁分配/釋放
- **實現**：ByteBuffer 池、ObjectPool
- **優勢**：減少 GC 壓力，提高分配效率

### 11. 效能監控與調優
#### JVM 調優參數
- **堆記憶體**：`-Xmx`, `-Xms` 控制堆大小
- **GC 選擇**：`-XX:+UseG1GC` 適合低延遲應用
- **直接記憶體**：`-XX:MaxDirectMemorySize` 控制堆外記憶體

#### 效能監控工具
- **JProfiler**：詳細的記憶體和 CPU 分析
- **VisualVM**：免費的 JVM 監控工具
- **JVM 內建**：`-XX:+PrintGC` 監控 GC 行為

#### Clojure 特定優化
- **類型提示（Type Hints）**：避免反射呼叫
- **原始型別（Primitives）**：使用 `^long`, `^double` 減少裝箱
- **Transducers**：避免中間集合的創建

## 執行環境設定

### 記憶體限制測試
專案提供記憶體限制配置：

```bash
# 記憶體限制測試（65MB）
clj -M:mem-limit -m core

# 極限測試（20MB）- 手動指定
clj -J-Xmx20m -J-Xms20m -m core
```

### 依賴套件
- `org.clojure/clojure` - 核心語言
- `org.clojure/data.csv` - CSV 處理
- `org.clojure/data.json` - JSON 處理
- `cheshire/cheshire` - 高效能 JSON 函式庫
- `org.clojure/core.async` - 非同步處理
- `ring` - Web 應用框架

## 實際操作建議

1. **先執行基礎練習**：從 `core.clj` 開始，理解基本概念
2. **觀察記憶體使用**：使用 JVM 監控工具觀察記憶體變化
3. **對比不同方法**：同時測試正確和錯誤的實作方式
4. **漸進式學習**：先理解概念，再學習進階技術
5. **實際測試**：使用專案提供的記憶體限制進行測試

## 常見問題與解決方案

### OutOfMemoryError
- **原因**：通常是破壞了惰性特性，將大資料載入記憶體
- **解決方案**：檢查是否使用了強制求值的函數

### 檔案處理過慢
- **原因**：可能沒有使用 BufferedInputStream
- **解決方案**：使用適當的 buffer 大小

### 中文字符亂碼
- **原因**：字符跨越 buffer 邊界被截斷
- **解決方案**：使用 CharsetDecoder 正確處理

## 實務應用案例

### 大型日誌檔分析系統
```clojure
;; 結合多種技術的實際應用
(defn analyze-logs [log-file]
  (with-open [channel (async-file-processing log-file)]
    (async/pipeline-blocking
      4  ; 4個並行處理器
      (async/chan)
      (comp (filter #(.contains % "ERROR"))
            (map parse-log-line)
            (partition-all 1000))  ; 微批次處理
      channel)))
```

### 高吞吐量資料轉換
- **場景**：ETL 處理、日誌分析、資料清洗
- **關鍵技術**：Transducers + core.async + 記憶體映射
- **效能目標**：GB 級資料，記憶體使用 < 100MB

### 即時串流處理
- **場景**：即時監控、訊息處理、事件驅動架構
- **關鍵技術**：Non-blocking I/O + Backpressure + Pipeline
- **效能目標**：低延遲 (<10ms)、高併發 (>1000 TPS)

這個專案提供了完整的學習路徑，從基礎概念到進階技術，幫助開發者掌握 Clojure 中的記憶體管理和檔案處理技能，並能應用於實際的高效能系統開發。
