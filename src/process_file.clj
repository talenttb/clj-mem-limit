(ns process-file
  (:require [clojure.java.io :as io])
  (:import [java.io FileInputStream BufferedInputStream]))

(defn gen-example-file [filename]
  "生成範例檔案"
  (try
    (spit filename "這是第一行\n這是第二行\n這是第三行\n這是很長的第四行，用來測試buffer讀取功能\n第五行結束")
    (println "已生成範例檔案:" filename)
    (catch Exception e
      (println "生成檔案錯誤:" (.getMessage e)))))

(defn read-entire-file [filename]
  "使用 slurp 讀取整個檔案並列印"
  (try
    (let [content (slurp filename)]
      (println "\n=== 使用 slurp 讀取整個檔案 ===")
      (println "檔案內容:")
      (println content))
    (catch Exception e
      (println "讀取檔案錯誤:" (.getMessage e)))))

(defn read-file-with-buffer [filename buffer-size]
  "使用 buffer 分段讀取檔案並列印"
  (try
    (println "\n=== 使用 buffer 分段讀取檔案 ===")
    (with-open [fis (FileInputStream. filename)
                bis (BufferedInputStream. fis)]
      (let [buffer (byte-array buffer-size)]
        (println "開始分段讀取檔案 (buffer size:" buffer-size "bytes):")
        (loop [bytes-read (.read bis buffer)
               chunk-num 1]
          (when (> bytes-read 0)
            (let [chunk (String. buffer 0 bytes-read "UTF-8")]
              (println (str "--- 片段 " chunk-num " ---"))
              (print chunk)
              (println "\n--- 片段結束 ---"))
            (recur (.read bis buffer) (inc chunk-num))))))
    (catch Exception e
      (println "讀取檔案錯誤:" (.getMessage e)))))

(defn read-file-line-by-line [filename]
  "逐行讀取檔案並列印"
  (try
    (println "\n=== 逐行讀取檔案 ===")
    (with-open [reader (io/reader filename)]
      (println "逐行讀取:")
      (doseq [[line-num line] (map-indexed vector (line-seq reader))]
        (println (str "第 " (inc line-num) " 行: " line))))
    (catch Exception e
      (println "讀取檔案錯誤:" (.getMessage e)))))

(comment
  ;; 生成範例檔案
  (gen-example-file "example.txt")
  
  ;; 方法1: 使用 slurp 直接讀取整個檔案
  (read-entire-file "example.txt")
  
  ;; 方法2: 使用 buffer 分段讀取 (每次讀取20 bytes來看效果)
  (read-file-with-buffer "example.txt" 20)
  
  ;; 額外方法: 逐行讀取
  (read-file-line-by-line "example.txt")
  
  ;; 執行所有範例
  (do
    (gen-example-file "example.txt")
    (read-entire-file "example.txt")
    (read-file-with-buffer "example.txt" 20)
    (read-file-line-by-line "example.txt"))
  )
