(ns json-demo
  "處理大型 JSON 檔案的範例"
  (:require [clojure.data.json :as clj-json]
            [cheshire.core :as cheshire]
            [clojure.java.io :as io]
            [clojure.string :as str]))

;;; 1. 產生大型 JSON 檔案
;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;

(defn generate-large-json
  "產生一個包含 `record-count` 筆紀錄的大型 JSON 檔案。
   使用 clojure.data.json 進行串流寫入，以節省記憶體。"
  [filename record-count]
  (println (str "正在產生 " filename "，包含 " record-count " 筆紀錄..."))
  (with-open [writer (io/writer filename)]
    (.write writer "[")
    (doseq [i (range record-count)]
      (let [user-record {:id i
                         :username (str "user" i)
                         :email (str "user" i "@example.com")
                         :active (rand-nth [true false])}]
        (clj-json/write user-record writer)
        (when (< i (dec record-count))
          (.write writer ","))))
    (.write writer "]"))
  (println "檔案產生完成。"))

(defn process-users-fully-in-memory
  "使用 `slurp` 將整個檔案讀入記憶體成為一個字串，然後一次性解析。
   警告：這是最簡單的方法，但對於大型檔案會輕易導致 OutOfMemoryError。"
  [filename]
  (let [;; `slurp` 會將整個檔案讀成一個巨大的字串
        json-string (slurp filename)
        ;; `parse-string` 會解析這個字串
        users (cheshire/parse-string json-string true)]
    ;; 一旦資料都在記憶體中，後續處理就和一般的序列操作一樣
    (->> users
         (filter :active)
         (map :username)
         (take 10)
         doall)))

;;; 2. 使用 Lazy Sequences 處理
;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;

(defn process-users-lazily
  "使用 Cheshire 的 parse-stream 回傳的延遲序列 (lazy sequence) 來處理檔案，
   這樣可以避免一次將整個檔案載入記憶體。"
  [filename]
  (with-open [rdr (io/reader filename)]
    ;; cheshire/parse-stream 的第二個參數 `true` 會將 JSON 物件轉為 Clojure 的關鍵字 map
    (let [users (cheshire/parse-stream rdr true)]
      ;; 這個 `->>` 串起了多個延遲操作，只有在最後 `doall` 時才會真正執行
      (->> users
           (filter :active)
           (map :username)
           (take 10) ; 只取前 10 個活躍使用者，避免印出過多內容
           doall)))) ; `doall` 會強制執行延遲序列並回傳結果

;;; 3. 並行處理與 Batch Size
;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;

(defn- process-batch
  "一個模擬耗時處理的輔助函式。
   這裡我們將使用者名稱轉為大寫。"
  [batch]
  ;; (Thread/sleep 10) ; 可以取消註解來模擬更長的 I/O 或 CPU 密集操作
  (map #(update % :username str/upper-case) batch))

(defn process-users-in-parallel-pmap
  "使用 `partition-all` 將延遲序列分批，再用 `pmap` (parallel map) 並行處理。
   選擇合適的 `batch-size` 對效能至關重要。"
  [filename batch-size]
  (with-open [rdr (io/reader filename)]
    (let [users (cheshire/parse-stream rdr true)
          batches (partition-all batch-size users)]
      ;; `pmap` 會在不同的執行緒中並行地對每個 batch 執行 `process-batch`
      (->> batches
           (pmap process-batch)
           (apply concat) ; 將處理完的批次結果合併回一個序列
           (filter :active)
           (map :username)
           (take 10)
           doall))))

;;; 4. 使用 Transducers 提升效能
;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;;

(defn process-users-with-transducer
  "使用 transducer 來組合轉換操作，避免產生中間延遲序列，提升效能。"
  [filename]
  (with-open [rdr (io/reader filename)]
    (let [users (cheshire/parse-stream rdr true)
          ;; 定義一個 transducer，它結合了 filter 和 map 的邏輯。
          ;; transducer 的執行順序與 `->>` 相反，是從左到右。
          xform (comp (filter :active)
                      (map :username))]
      ;; `sequence` 會將 transducer 應用於序列。
      ;; `take` 放在外面，因為 transducer 本身是無限的，我們需要從外部限制結果數量。
      (->> (sequence xform users)
           (take 10)
           doall))))


(comment
  ;;
  ;; 如何在 REPL 中執行這些範例
  ;; ===============================
  ;; 將游標放在每個 S-expression (括號內的表達式) 的結尾，
  ;; 然後使用你的編輯器/IDE 提供的 "Evaluate form" 功能來執行它。
  ;; (例如，在 VS Code Calva 中是 Ctrl+Enter 或 Alt+Enter)
  ;;

  ;; --- 步驟 1: 產生測試檔案 ---
  ;; 產生一個包含 100,000 筆紀錄的 JSON 檔案。
  ;; 這個動作只需要做一次。
  (generate-large-json "large-data.json" 100000)


  ;; --- 步驟 2: 延遲序列處理 ---
  ;; 這是最基本且記憶體效率最高的方法。
  (time
   (let [result (process-users-lazily "large-data.json")]
     (println "Lazy processing result:" result)))
  ;; "Elapsed time: XXX.XXX msecs"
  ;; Lazy processing result: (userX userY ...)

    ;; 最簡單，但風險最高。直接 `slurp` 整個檔案。
  ;; 如果檔案太大或 JVM heap 空間不足，這一行就會拋出 OutOfMemoryError。
  (time
   (let [result (process-users-fully-in-memory "large-data.json")]
     (println "In-memory processing result:" result)))


  ;; --- 步驟 3: 並行處理 ---
  ;; 當每個元素的處理很耗時 (CPU-bound) 時，這個方法可以加速。
  ;; 這裡我們使用 10,000 的批次大小。
  (time
   (let [result (process-users-in-parallel-pmap "large-data.json" 10000)]
     (println "Parallel processing result:" result)))
  ;; "Elapsed time: YYY.YYY msecs"
  ;; Parallel processing result: (USERX USERY ...)


  ;; --- 步驟 4: Transducer 處理 ---
  ;; 當有多個轉換步驟時，這個方法通常效能最好，因為它避免了中間序列的產生。
  (time
   (let [result (process-users-with-transducer "large-data.json")]
     (println "Transducer processing result:" result)))
  ;; "Elapsed time: ZZZ.ZZZ msecs"
  ;; Transducer processing result: (userX userY ...)

)
