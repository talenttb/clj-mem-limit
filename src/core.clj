(ns core
  (:require
   [clojure.java.io :as io]
   [clojure.string :as str]))

(defn gen-large-file
  []
  (println "Generating large file...")
  (with-open [writer (io/writer "large-file.txt")]
    (dotimes [_ 5000000]
      (.write writer (str (rand-int 1000)))
      (.newLine writer)))
  (println "File generated."))

(defn process-large-file-reduce-correct []
  (with-open [rdr (io/reader "large-file.txt")]
    (let [lines (line-seq rdr) ; line-seq 是惰性的，這很好
          numbers (map #(Integer/parseInt %) lines)] ; map 也是惰性的
      ;; 錯誤點：`reduce` 在這裡會嘗試將整個 `numbers` 序列載入記憶體
      (reduce + numbers))))

(defn process-large-file-reduce-correct-v2 []
  (with-open [rdr (io/reader "large-file.txt")]
    (let [lines (line-seq rdr)
          numbers (map #(Integer/parseInt %) lines)]
      ;; 正確：`reduce` 帶有初始值 (0)，它會一次處理一個元素，不會將整個序列載入記憶體
      (reduce + 0 numbers))))      

(defn process-large-file-apply-correct []
  (with-open [rdr (io/reader "large-file.txt")]
    ;; 錯誤點：apply 會在調用 `+` 函數之前，將所有數字收集到一個列表中
    ;; 這會導致 OutOfMemoryError
    (apply + (map #(Integer/parseInt %) (line-seq rdr)))))

;; 也可以使用 `transduce` 來獲得更好的性能
(defn process-large-file-transducer []
  (with-open [rdr (io/reader "large-file.txt")]
    (let [lines (line-seq rdr)
          string->int (map #(Integer/parseInt %))] ; 這是 transducer
      ;; transduce 是專為高效、流式處理而設計的
      (transduce string->int + 0 lines))))

(defn process-large-file-oom-v1 []
  (with-open [rdr (io/reader "large-file.txt")]
    ;; 使用 vec 強制將所有數據收集到內存中
    (let [all-numbers (vec (map #(Integer/parseInt %) (line-seq rdr)))]
      (apply + all-numbers))))

(defn process-large-file-oom-v2 []
  (with-open [rdr (io/reader "large-file.txt")]
    ;; doall 會強制求值整個序列並保持在內存中
    (apply + (doall (map #(Integer/parseInt %) (line-seq rdr))))))

(defn process-large-file-oom-v4 []
  (with-open [rdr (io/reader "large-file.txt")]
    ;; into 會將所有元素收集到一個向量中
    (apply + (into [] (map #(Integer/parseInt %) (line-seq rdr))))))

(defn group-logs-wrong []
  (with-open [rdr (io/reader "large-file.txt")]
    ;; 錯誤點：`group-by` 為了創建分組，需要讀取並儲存檔案中的每一行。
    ;; 如果檔案達到 GB 級別，記憶體會被耗盡。
    (group-by #(first (str/split % #":")) (line-seq rdr))))

;; 同樣地，排序也有同樣的問題
(defn sort-lines-wrong []
  (with-open [rdr (io/reader "large-file.txt")]
    ;; 錯誤點：`sort` 必須看到所有行才能確定哪一行是第一行。
    ;; 這會將整個檔案讀入記憶體進行排序。
    (sort (line-seq rdr))))

(defn count-logs-by-level-correct []
  (with-open [rdr (io/reader "large-file.txt")]
    (let [lines (line-seq rdr)
          levels (map #(first (str/split % #":")) lines)]
      ;; `frequencies` 仍然會建立一個 map，但 map 的大小取決於 key (日誌級別) 的數量，
      ;; 而不是日誌行的總數。這通常是可以接受的。
      ;; reduce 也能以流式方式完成這個任務。
      (reduce (fn [counts level]
                (update counts level (fnil inc 0)))
              {}
              levels))))

(comment
  (gen-large-file)
  
  (process-large-file-reduce-correct)
  (process-large-file-reduce-correct-v2)
  (process-large-file-apply-correct)
  (process-large-file-transducer)

  ;; vec/doall/into 強制收集
  (process-large-file-oom-v1)
  (process-large-file-oom-v2)
  (process-large-file-oom-v4)

  ;; group/sort 強制收集
  (group-logs-wrong)
  (sort-lines-wrong)
  (count-logs-by-level-correct)
  ;;
  )
