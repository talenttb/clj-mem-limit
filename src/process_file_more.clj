(ns process-file-more
  (:require [clojure.java.io :as io]
            [clojure.core.async :as async]))

;; 統一使用的檔案名稱
(def large-file "large-data.txt")

;; ===========================================
;; 資料生成函數
;; ===========================================

(defn generate-large-text-file
  "生成大型文字檔案（用於測試串流處理）"
  ([filename] (generate-large-text-file filename 10000))
  ([filename num-lines]
   (with-open [writer (io/writer filename)]
     (doseq [i (range num-lines)]
       (.write writer (str "Line " i ": " 
                          (apply str (repeat (+ 50 (rand-int 100)) \X)) 
                          "\n"))
       (when (zero? (mod i 100))
         (.write writer (str "CHECKPOINT: Reached line " i "\n")))
       (when (zero? (mod i 250))
         (.write writer (str "ERROR: Simulated error at line " i "\n")))))))

;; ===========================================
;; 一次讀取檔案（全部載入記憶體）
;; ===========================================

(defn read-file-at-once
  "一次讀取整個檔案為字串"
  [file-path]
  (slurp file-path))

(defn read-all-lines
  "讀取所有行到一個向量"
  [file-path]
  (with-open [reader (io/reader file-path)]
    (doall (line-seq reader))))

(defn read-and-process-all
  "一次讀取並處理所有資料"
  [file-path]
  (let [lines (read-all-lines file-path)]
    (println "總行數:" (count lines))
    (println "檔案大小:" (count (read-file-at-once file-path)) "字元")
    (println "記憶體使用：整個檔案都載入記憶體")
    lines))

;; ===========================================
;; 串流讀取檔案（逐步處理）
;; ===========================================

(defn process-file-streaming
  "使用 line-seq 串流處理"
  [file-path process-fn]
  (with-open [reader (io/reader file-path)]
    (doseq [line (line-seq reader)]
      (process-fn line))))

(defn reduce-file-streaming
  "使用 reducers 進行串流處理"
  [file-path reduce-fn initial-value]
  (with-open [reader (io/reader file-path)]
    (reduce reduce-fn initial-value (line-seq reader))))

(defn transform-file-streaming
  "使用 transducers 串流處理"
  [file-path xform]
  (with-open [reader (io/reader file-path)]
    (into [] xform (line-seq reader))))

(defn find-patterns-streaming
  "串流搜尋特定模式"
  [file-path pattern]
  (with-open [reader (io/reader file-path)]
    (doall (keep-indexed (fn [idx line]
                          (when (.contains line pattern)
                            {:line-number (inc idx)
                             :content line}))
                        (line-seq reader)))))

(defn process-file-with-early-termination
  "支援早期終止的串流處理"
  [file-path condition-fn]
  (with-open [reader (io/reader file-path)]
    (loop [lines (line-seq reader)
           processed 0]
      (if-let [line (first lines)]
        (do
          (when (zero? (mod processed 1000))
            (println "已處理" processed "行..."))
          (if (condition-fn line)
            (do
              (println "終止條件達成於第" processed "行:" line)
              processed)
            (recur (rest lines) (inc processed))))
        processed))))

(defn async-file-processing
  "使用 core.async 進行非同步串流處理"
  [file-path]
  (let [ch (async/chan 100)]
    (async/go
      (with-open [reader (io/reader file-path)]
        (doseq [line (line-seq reader)]
          (async/>! ch line))
        (async/close! ch)))
    ch))

;; ===========================================
;; 大檔案處理示範
;; ===========================================

(defn demo-large-file-comparison
  "大檔案處理比較示範"
  []
  (println "=== 生成大檔案（10,000行）===")
  (generate-large-text-file large-file 10000)
  (println "檔案生成完成：" large-file)
  
  (println "\n=== 一次讀取方式 ===")
  (println "警告：會將整個檔案載入記憶體！")
  (time 
    (let [lines (read-and-process-all large-file)]
      (println "ERROR 行數:" (count (filter #(.contains % "ERROR") lines)))
      (println "CHECKPOINT 行數:" (count (filter #(.contains % "CHECKPOINT") lines)))))
  
  (println "\n=== 串流讀取方式 ===")
  (println "記憶體使用量固定，逐行處理")
  
  ;; 使用 process-file-streaming 逐行處理
  (println "使用 process-file-streaming 搜尋 CHECKPOINT:")
  (time
    (let [checkpoint-count (atom 0)]
      (process-file-streaming large-file
                             (fn [line]
                               (when (.contains line "CHECKPOINT")
                                 (swap! checkpoint-count inc)
                                 (when (<= @checkpoint-count 3)
                                   (println "  找到:" line)))))
      (println "總共找到" @checkpoint-count "個 CHECKPOINT")))
  
  ;; 使用 reduce-file-streaming 統計總行數
  (println "使用 reduce-file-streaming 統計總行數:")
  (time
    (let [line-count (reduce-file-streaming large-file
                                           (fn [count _] (inc count))
                                           0)]
      (println "串流統計總行數:" line-count)))
  
  ;; 使用 find-patterns-streaming 搜尋特定模式
  (println "使用 find-patterns-streaming 搜尋 ERROR:")
  (time
    (let [error-lines (find-patterns-streaming large-file "ERROR")]
      (println "串流找到 ERROR 行數:" (count error-lines))
      (doseq [error (take 3 error-lines)]
        (println "  第" (:line-number error) "行:" (:content error)))))
  
  ;; 使用 transform-file-streaming 和 transducers 過濾
  (println "使用 transform-file-streaming 和 transducers 過濾 CHECKPOINT:")
  (time
    (let [checkpoints (transform-file-streaming large-file
                                               (comp (filter #(.contains % "CHECKPOINT"))
                                                     (take 5)))]
      (println "前5個 CHECKPOINT:")
      (doseq [cp checkpoints]
        (println "  " cp))))
  
  ;; 早期終止示範
  (println "\n=== 早期終止示範 ===")
  (time
    (let [processed (process-file-with-early-termination 
                     large-file
                     #(.contains % "ERROR"))]
      (println "處理了" processed "行後遇到第一個 ERROR 並停止")))
  
  ;; 非同步處理示範
  (println "\n=== 非同步處理示範 ===")
  (let [file-channel (async-file-processing large-file)]
    (async/go-loop [count 0
                    error-count 0]
      (if-let [line (async/<! file-channel)]
        (let [new-error-count (if (.contains line "ERROR") 
                               (inc error-count) 
                               error-count)]
          (when (zero? (mod count 2000))
            (println "非同步已處理" count "行，發現" new-error-count "個錯誤"))
          (recur (inc count) new-error-count))
        (println "非同步處理完成：總計" count "行，" error-count "個錯誤"))))
  
  (println "\n=== 記憶體使用比較總結 ===")
  (println "一次讀取：")
  (println "  優點：程式碼簡單，可隨機存取")
  (println "  缺點：記憶體使用量 = 檔案大小，大檔案會 OOM")
  (println "串流讀取：")
  (println "  優點：記憶體使用量固定，適合任意大小檔案")
  (println "  缺點：程式碼較複雜，無法隨機存取"))

(comment
  ;; 執行示範
  (demo-large-file-comparison)
  ;;
  )
