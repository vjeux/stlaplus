(* Sends damaged messages to tlapm's language server and to its port and compares what they answer: lengths that are wrong,
   texts that are no JSON, values of another kind, fields that are missing, methods that do not exist, messages in a wrong
   order.

   broken_sessions [-j JOBS] [-w DIR] [-n SHOWN] SEED COUNT REFERENCE PORT MODULE *)

let jobs = ref 4
let dir = ref "broken_sessions.out"
let shown = ref 10
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> ""
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

let json s =
  let b = Buffer.create (String.length s + 10) in
  Buffer.add_char b '"';
  String.iter (function '"' -> Buffer.add_string b "\\\"" | '\\' -> Buffer.add_string b "\\\\" | '\n' -> Buffer.add_string b "\\n" | '\r' -> Buffer.add_string b "\\r" | '\t' -> Buffer.add_string b "\\t" | c -> Buffer.add_char b c) s;
  Buffer.add_char b '"';
  Buffer.contents b

(** The messages of a session, without proving anything. *)
let session text =
  let id = ref 0 in
  let uri = json "file:///tmp/Module.tla" in
  let doc = Printf.sprintf "{\"uri\":%s}" uri in
  let notify m p = Printf.sprintf "{\"jsonrpc\":\"2.0\",\"method\":%s,\"params\":%s}" (json m) p in
  let request m p = incr id; Printf.sprintf "{\"jsonrpc\":\"2.0\",\"id\":%d,\"method\":%s,\"params\":%s}" !id (json m) p in
  (* These two have no parameters. *)
  let bare s = Str.global_replace (Str.regexp_string ",\"params\":null") "" s in
  let command name args = request "workspace/executeCommand" (Printf.sprintf "{\"command\":%s,\"arguments\":[%s]}" (json name) (String.concat "," args)) in
  let range a b c d = Printf.sprintf "{\"start\":{\"line\":%d,\"character\":%d},\"end\":{\"line\":%d,\"character\":%d}}" a b c d in
  let at l c = Printf.sprintf "{\"textDocument\":%s,\"position\":{\"line\":%d,\"character\":%d}}" doc l c in
  let lines = String.split_on_char '\n' text in
  let places = List.filteri (fun i _ -> i mod 7 = 3) (List.mapi (fun i l -> i, l) lines) |> List.filteri (fun i _ -> i < 6) in
  let ask () =
    List.concat_map
      (fun (i, _) ->
        [ request "textDocument/codeAction" (Printf.sprintf "{\"textDocument\":%s,\"range\":%s,\"context\":{\"diagnostics\":[]}}" doc (range i 2 i 2)); request "textDocument/prepareRename" (at i 2);
          request "textDocument/rename" (Printf.sprintf "{\"textDocument\":%s,\"position\":{\"line\":%d,\"character\":2},\"newName\":\"new\"}" doc i); command "tlaplus.tlaps.currentProofStep.set.lsp" [ doc; range i 2 i 2 ] ])
      places
  in
  let first =
    [ request "initialize" "{\"processId\":null,\"clientInfo\":{\"name\":\"test\",\"version\":\"1\"},\"rootUri\":null,\"capabilities\":{\"window\":{\"workDoneProgress\":true}},\"initializationOptions\":{\"moduleSearchPaths\":[\"/tmp\"],\"decompositionDisjCases\":true}}"; notify "initialized" "{}";
      notify "textDocument/didOpen" (Printf.sprintf "{\"textDocument\":{\"uri\":%s,\"languageId\":\"tlaplus\",\"version\":1,\"text\":%s}}" uri (json text)) ]
  in
  let middle = ask () @ [ request "textDocument/diagnostic" (Printf.sprintf "{\"textDocument\":%s}" doc); command "tlaplus.tlaps.proofStepMarkers.fetch.lsp" [ doc ]; command "tlaplus.tlaps.moduleSearchPaths.updated.lsp" [ json "/tmp" ] ] in
  let changed = notify "textDocument/didChange" (Printf.sprintf "{\"textDocument\":{\"uri\":%s,\"version\":2},\"contentChanges\":[{\"text\":%s}]}" uri (json (text ^ "\n"))) in
  let last = ask () @ [ notify "textDocument/didSave" (Printf.sprintf "{\"textDocument\":%s}" doc); notify "$/cancelRequest" "{\"id\":3}"; notify "textDocument/didClose" (Printf.sprintf "{\"textDocument\":%s}" doc); bare (request "shutdown" "null"); bare (notify "exit" "null") ] in
  first @ middle @ [ changed ] @ last

let rnd n = Random.int (max 1 n)
let pick l = List.nth l (rnd (List.length l))
let cut s i n = String.sub s 0 i ^ String.sub s (i + n) (String.length s - i - n)
let put s i n t = String.sub s 0 i ^ t ^ String.sub s (i + n) (String.length s - i - n)

(** The places of the values in a text that is JSON: numbers, texts, words, and whole lists and objects. *)
let values s =
  let n = String.length s in
  let out = ref [] in
  let rec value i =
    let from = i in
    let j =
      match s.[i] with
      | '"' -> text (i + 1)
      | '{' | '[' -> inside (i + 1)
      | _ -> let j = ref i in while !j < n && not (String.contains ",]}: " s.[!j]) do incr j done; !j
    in
    out := (from, j - from) :: !out;
    j
  and text i = if s.[i] = '\\' then text (i + 2) else if s.[i] = '"' then i + 1 else text (i + 1)
  and inside i = if s.[i] = '}' || s.[i] = ']' then i + 1 else if String.contains ",: " s.[i] then inside (i + 1) else inside (value i) in
  (try ignore (value 0) with Invalid_argument _ -> ());
  Array.of_list !out

let odd = [ "null"; "true"; "0"; "-1"; "1.5"; "1e400"; "99999999999999999999"; "4611686018427387904"; "\"\""; "\"x\""; "\"\\u00e4\\ud83d\\ude00\""; "\"\\ud800\""; "[]"; "{}"; "[null]"; "{\"a\":1}"; "nul"; "\"open"; "'x'"; "NaN"; "-"; "01"; ""; "[[[[[[]]]]]]"; "\"file:///tmp/Other.tla\""; "\"\\q\""; "2"; "3" ]

(** Damages one message. *)
let damage s =
  let v = values s in
  let value f = if Array.length v = 0 then s else let i, n = v.(rnd (Array.length v)) in f i n in
  match rnd 12 with
  | 0 | 1 | 2 | 3 -> value (fun i n -> put s i n (pick odd))
  | 4 -> value (fun i n -> cut s i n)
  | 5 -> value (fun i n -> let j, m = v.(rnd (Array.length v)) in put s i n (String.sub s j m))
  | 6 -> let i = rnd (String.length s) in cut s i (min (1 + rnd 5) (String.length s - i))
  | 7 -> let i = rnd (String.length s) in put s i 1 (String.make 1 (Char.chr (rnd 256)))
  | 8 -> let i = rnd (String.length s) in put s i 0 (pick [ "{"; "}"; "["; "]"; ","; ":"; "\""; "\\"; " "; "\n"; "\000"; "\255"; "1" ])
  | 9 -> String.sub s 0 (rnd (String.length s))
  | 10 -> (match Str.search_forward (Str.regexp "\"method\":\"[^\"]*\"") s 0 with i -> put s i (String.length (Str.matched_string s)) (Printf.sprintf "\"method\":\"%s\"" (pick [ "textDocument/hover"; "textDocument/completion"; "no/such"; ""; "initialize"; "shutdown"; "exit"; "textDocument/didOpen"; "textDocument/codeAction"; "workspace/executeCommand"; "$/progress"; "window/workDoneProgress/cancel" ])) | exception Not_found -> s)
  | _ -> value (fun i n -> put s i n (String.sub s i n ^ String.sub s i n))

let frame s = Printf.sprintf "Content-Length: %d\r\n\r\n%s" (String.length s) s

let odd_frame s =
  let n = String.length s in
  match rnd 14 with
  | 0 -> Printf.sprintf "Content-Length: %d\r\n\r\n%s" (n - 1 - rnd 5) s
  | 1 -> Printf.sprintf "Content-Length: %d\r\n\r\n%s" (n + 1 + rnd 5) s
  | 2 -> Printf.sprintf "Content-Length: %s\r\n\r\n%s" (pick [ "-5"; "abc"; ""; "0"; "1e3"; "99999999999999999999"; "0x10"; "12 "; " 12" ]) s
  | 3 -> Printf.sprintf "\r\n%s" s
  | 4 -> Printf.sprintf "content-length: %d\r\n\r\n%s" n s
  | 5 -> Printf.sprintf "Content-Type: application/vscode-jsonrpc; charset=utf-8\r\nContent-Length: %d\r\n\r\n%s" n s
  | 6 -> Printf.sprintf "Content-Length: %d\r\nContent-Type: application/vscode-jsonrpc; charset=%s\r\n\r\n%s" n (pick [ "utf-8"; "utf8"; "latin1"; "" ]) s
  | 7 -> Printf.sprintf "Content-Length: %d\n\n%s" n s
  | 8 -> Printf.sprintf "Content-Length:%d\r\n\r\n%s" n s
  | 9 -> Printf.sprintf "Content-Length: %d\r\nContent-Length: %d\r\n\r\n%s" n (rnd 100) s
  | 10 -> Printf.sprintf "Content-Length %d\r\n\r\n%s" n s
  | 11 -> Printf.sprintf "%sContent-Length: %d\r\n\r\n%s" (pick [ "x"; "\r\n"; "\r\n\r\n"; "Foo: bar\r\n"; "Foo\r\n" ]) n s
  | 12 -> "Content-Length: 2\r\n\r\n{}" ^ frame s
  | _ -> Printf.sprintf "Content-Length: %d\r\n\r\n" n

let input messages =
  let a = Array.of_list messages in
  let bad = Array.make (Array.length a) false in
  for _ = 1 to 1 + rnd 3 do bad.(if rnd 5 = 0 then rnd 3 else rnd (Array.length a)) <- true done;
  let l = Array.to_list (Array.mapi (fun i s -> if not bad.(i) then frame s else if rnd 4 = 0 then odd_frame s else frame (damage s)) a) in
  let l = match rnd 12 with 0 -> List.filter (fun _ -> rnd 10 > 0) l | 1 -> List.concat_map (fun x -> if rnd 10 = 0 then [ x; x ] else [ x ]) l | 2 -> List.tl l | 3 -> (match l with x :: y :: r -> y :: x :: r | l -> l) | _ -> l in
  String.concat "" l

(** The input ends when the server was quiet for half a second: it ends then too, and does not send what it still has. *)
let run program ~input ~out ~err ~dir =
  let text = read input in
  let create f = Unix.openfile f [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] 0o644 in
  let i, w = Unix.pipe () and o = create out and e = create err in
  let pid =
    match Unix.fork () with
    | 0 ->
        Sys.chdir dir;
        Unix.dup2 i Unix.stdin; Unix.dup2 o Unix.stdout; Unix.dup2 e Unix.stderr;
        List.iter Unix.set_close_on_exec [ i; w; o; e ];
        Sys.set_signal Sys.sigpipe Sys.Signal_default;
        (try Unix.execv program [| program; "--stdio" |] with _ -> Unix._exit 126)
    | pid -> pid
  in
  List.iter Unix.close [ i; o; e ];
  Unix.set_nonblock w;
  let opened = ref true in
  let close () = if !opened then (Unix.close w; opened := false) in
  let send from =
    if (not !opened) || from >= String.length text then 0
    else match Unix.write_substring w text from (String.length text - from) with n -> n | exception Unix.Unix_error ((Unix.EAGAIN | Unix.EINTR), _, _) -> 0 | exception Unix.Unix_error _ -> close (); 0
  in
  let start = Unix.gettimeofday () in
  let rec go from old since =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ ->
        let now = Unix.gettimeofday () in
        let sent = send from in
        let size = (Unix.stat out).Unix.st_size + (Unix.stat err).Unix.st_size in
        let since = if sent > 0 || size <> old then now else since in
        if now -. since > 0.5 then close ();
        if now -. since > 4. || now -. start > 60. then (Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); "did not end") else (Unix.sleepf 0.003; go (from + sent) size since)
    | _, Unix.WEXITED n -> Printf.sprintf "exit %d" n
    | _ -> "signal"
  in
  let how = go 0 0 start in
  close ();
  how

let plain program s =
  s
  |> Str.global_replace (Str.regexp_string (Filename.dirname (Filename.dirname program))) "HOME"
  |> Str.global_replace (Str.regexp "^.*\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n") ""
  |> Str.global_replace (Str.regexp "^ *\n") ""

let () =
  let rec options = function "-w" :: d :: l -> dir := d; options l | "-j" :: n :: l -> jobs := int_of_string n; options l | "-n" :: n :: l -> shown := int_of_string n; options l | l -> l in
  match options (List.tl (Array.to_list Sys.argv)) with
  | [ seed; count; reference; port; file ] ->
      let seed = int_of_string seed and count = int_of_string count in
      if Filename.is_relative !dir then dir := Filename.concat (Sys.getcwd ()) !dir;
      remove !dir;
      Sys.mkdir !dir 0o755;
      Sys.set_signal Sys.sigpipe Sys.Signal_ignore;
      let messages = session (read file) in
      let name i s = Filename.concat !dir (Printf.sprintf "%d.%s" i s) in
      let worker w =
        let oc = open_out (Filename.concat !dir (Printf.sprintf "results%d" w)) in
        for i = 0 to count - 1 do
          if i mod !jobs = w then begin
            Random.init ((seed * 1000003) + i);
            write (name i "in") (if i = 0 then String.concat "" (List.map frame messages) else input messages);
            let go side program =
              let how = run program ~input:(name i "in") ~out:(name i (side ^ ".out")) ~err:(name i (side ^ ".err")) ~dir:"/" in
              let o = plain program (read (name i (side ^ ".out"))) and e = plain program (read (name i (side ^ ".err"))) in
              write (name i (side ^ ".out")) o; write (name i (side ^ ".err")) e;
              how, o, e
            in
            let ((ha, oa, ea) as a) = go "ref" reference in
            let ((hb, ob, eb) as b) = go "prt" port in
            (* When the server ends because of an error, it is chance how much of what it had to say is out already. *)
            let begins x y = String.starts_with ~prefix:x y || String.starts_with ~prefix:y x in
            let cut = a <> b && ha = hb && ha <> "exit 0" && ea = eb && begins oa ob in
            Printf.fprintf oc "%s\t%d\t%s\n%!" (if a = b then "same" else if cut then "cut" else "differ") i (String.concat ", " (List.filter (( <> ) "") [ (if ha <> hb then ha ^ " / " ^ hb else ""); (if oa <> ob then "output" else ""); (if ea <> eb then "log" else "") ]) ^ "\t" ^ ha ^ "\t" ^ string_of_int (List.length (Str.split_delim (Str.regexp_string "Content-Length: ") oa) - 1));
            if a = b || cut then List.iter (fun x -> remove (name i x)) [ "in"; "ref.out"; "ref.err"; "prt.out"; "prt.err" ]
          end
        done;
        close_out oc
      in
      let pids = List.init !jobs (fun w -> match Unix.fork () with 0 -> worker w; Unix._exit 0 | pid -> pid) in
      List.iter (fun p -> ignore (Unix.waitpid [] p)) pids;
      let l = List.concat (List.init !jobs (fun w -> List.filter (( <> ) "") (String.split_on_char '\n' (read (Filename.concat !dir (Printf.sprintf "results%d" w)))))) in
      let same, other = List.partition (String.starts_with ~prefix:"same") l in
      let cut, other = List.partition (String.starts_with ~prefix:"cut") other in
      List.iteri (fun i s -> if i < !shown then print_endline s) other;
      let ends = Hashtbl.create 10 in
      List.iter (fun s -> let e = List.nth (String.split_on_char '\t' s) 3 in Hashtbl.replace ends e (1 + try Hashtbl.find ends e with Not_found -> 0)) l;
      let answers = List.fold_left (fun n s -> n + int_of_string (List.nth (String.split_on_char '\t' s) 4)) 0 l in
      Printf.printf "%d damaged sessions of %d messages, %d messages came back: %d the same, %d the same up to where the server ended with an error, %d differ; the original ended with %s\n" (List.length l) (List.length messages) answers (List.length same) (List.length cut) (List.length other) (String.concat ", " (List.sort compare (Hashtbl.fold (fun e n l -> Printf.sprintf "%s: %d" e n :: l) ends [])));
      if other = [] then remove !dir;
      exit (if other = [] then 0 else 1)
  | _ -> prerr_endline "broken_sessions [-j JOBS] [-w DIR] [-n SHOWN] SEED COUNT REFERENCE PORT MODULE"; exit 2
