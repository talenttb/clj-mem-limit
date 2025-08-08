(ns nio-buffer-demo
  (:require [clojure.java.io :as io])
  (:import [java.nio.file Files Paths]
           [java.nio.channels FileChannel]
           [java.nio ByteBuffer]
           [java.nio.charset StandardCharsets CharsetDecoder CoderResult]
           [java.io RandomAccessFile]))

(defn gen-chinese-example-file [filename]
  "生成包含中文的範例檔案"
  (try
    (spit filename "你好世界\n這是中文測試\n混合English和中文\n很長的一行用來測試buffer處理：今天天氣真好，適合寫程式！" :encoding "UTF-8")
    (println "已生成中文範例檔案:" filename)
    (catch Exception e
      (println "生成檔案錯誤:" (.getMessage e)))))

(defn read-with-incomplete-char-handling [filename buffer-size]
  "處理不完整中文字符的讀取 - 修正版"
  (try
    (println "\n=== NIO2 處理不完整中文字符 (修正版) ===")
    (let [path (Paths/get filename (into-array String []))
          decoder (.newDecoder StandardCharsets/UTF_8)
          _ (.onMalformedInput decoder java.nio.charset.CodingErrorAction/REPORT)
          _ (.onUnmappableCharacter decoder java.nio.charset.CodingErrorAction/REPORT)]
      
      (with-open [channel (FileChannel/open path (into-array [java.nio.file.StandardOpenOption/READ]))]
        (let [byte-buffer (ByteBuffer/allocate buffer-size)
              char-buffer (java.nio.CharBuffer/allocate (* buffer-size 4)) ; 增大字符緩衝區
              incomplete-bytes (atom (byte-array 0))] ; 使用 atom 來保存不完整的字節
          
          (loop [chunk-num 1]
            (let [bytes-read (.read channel byte-buffer)]
              (if (> bytes-read 0)
                (do
                  (println (str "\n--- 處理片段 " chunk-num " (讀取 " bytes-read " bytes) ---"))
                  
                  ;; 準備處理數據
                  (.flip byte-buffer)
                  
                  ;; 如果有之前保存的不完整字節，先合併
                  (let [prev-incomplete @incomplete-bytes
                        total-bytes (+ (count prev-incomplete) (.remaining byte-buffer))
                        combined-buffer (ByteBuffer/allocate total-bytes)]
                    
                    ;; 合併數據
                    (when (> (count prev-incomplete) 0)
                      (.put combined-buffer prev-incomplete)
                      (println "合併之前保存的" (count prev-incomplete) "個不完整字節"))
                    
                    (.put combined-buffer byte-buffer)
                    (.flip combined-buffer)
                    (.clear char-buffer)
                    
                    ;; 嘗試解碼
                    (let [result (.decode decoder combined-buffer char-buffer false)]
                      (cond
                        (.isUnderflow result)
                        (do
                          ;; 解碼成功，但可能還有未處理的字節
                          (.flip char-buffer)
                          (let [decoded-text (.toString char-buffer)]
                            (when (> (count decoded-text) 0)
                              (println "解碼成功:" decoded-text)))
                          
                          ;; 保存剩餘的不完整字節
                          (if (.hasRemaining combined-buffer)
                            (let [remaining-count (.remaining combined-buffer)
                                  remaining-bytes (byte-array remaining-count)]
                              (.get combined-buffer remaining-bytes)
                              (reset! incomplete-bytes remaining-bytes)
                              (println "保存" remaining-count "個不完整字節供下次處理"))
                            (reset! incomplete-bytes (byte-array 0))))
                        
                        (.isOverflow result)
                        (println "字符緩衝區溢出 - 需要增大緩衝區")
                        
                        (.isMalformed result)
                        (println "遇到格式錯誤的字節序列")
                        
                        (.isUnmappable result)
                        (println "遇到無法映射的字節序列")
                        
                        :else
                        (println "未知的解碼結果")))
                  
                  ;; 清理並準備下次讀取
                  (.clear byte-buffer)
                  (recur (inc chunk-num))))
                
                ;; 沒有更多數據時，處理最後的不完整字節
                (do
                  (when (> (count @incomplete-bytes) 0)
                    (println "\n--- 處理最後的不完整字節 ---")
                    (let [final-buffer (ByteBuffer/wrap @incomplete-bytes)]
                      (.clear char-buffer)
                      (let [result (.decode decoder final-buffer char-buffer true)] ; endOfInput = true
                        (.flip char-buffer)
                        (let [final-text (.toString char-buffer)]
                          (if (> (count final-text) 0)
                            (println "最後解碼:" final-text)
                            (println "最後的字節無法解碼成完整字符"))))))
                  (println "\n檔案讀取完成"))))))))
    
    (catch Exception e
      (println "讀取檔案錯誤:" (.getMessage e))
      (.printStackTrace e))))

(defn simple-buffer-demo [filename buffer-size]
  "簡化版的 buffer 演示，用於對比"
  (try
    (println "\n=== 簡化版 Buffer 演示 ===")
    (let [path (Paths/get filename (into-array String []))]
      (with-open [channel (FileChannel/open path (into-array [java.nio.file.StandardOpenOption/READ]))]
        (let [buffer (ByteBuffer/allocate buffer-size)]
          (loop [chunk-num 1]
            (let [bytes-read (.read channel buffer)]
              (when (> bytes-read 0)
                (println (str "\n--- 片段 " chunk-num " (讀取 " bytes-read " bytes) ---"))
                (.flip buffer)
                
                ;; 嘗試直接轉換為字符串 (可能會有亂碼)
                (let [bytes (byte-array (.remaining buffer))]
                  (.get buffer bytes)
                  (println "原始字節數量:" (count bytes))
                  (println "嘗試轉換為字符串:" (String. bytes StandardCharsets/UTF_8)))
                
                (.clear buffer)
                (recur (inc chunk-num))))))))
    (catch Exception e
      (println "簡化演示錯誤:" (.getMessage e))
      (.printStackTrace e))))

(comment
  ;; 生成中文範例檔案
  (gen-chinese-example-file "chinese-example.txt")
  
  ;; 先試試簡化版
  (simple-buffer-demo "chinese-example.txt" 8)
  
  ;; 測試修正後的不完整字符處理
  (read-with-incomplete-char-handling "chinese-example.txt" 8)
  
  ;; 執行基本測試
  (do
    (gen-chinese-example-file "chinese-example.txt")
    (simple-buffer-demo "chinese-example.txt" 8)
    (read-with-incomplete-char-handling "chinese-example.txt" 8))
  )
