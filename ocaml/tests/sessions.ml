(* Talks to tlapm's language server and to its port in the same way and compares what they answer.

   sessions [-j JOBS] [-t SECONDS] [-w DIR] [-n SHOWN] [-k] [-l POSITIONS] [-tcp] REFERENCE PORT OPTIONS... -- MODULES...

   For each module the client opens it, asks for what an editor asks for at up to POSITIONS places, lets the server prove it,
   changes it and asks again. The server starts the `tlapm` beside it; the variables of `prover.ml` say where the provers
   are, STLA_STEADY is the library made of `steady.c`. While something is proved the server sends states every half second:
   of those only the last one is compared, since the others depend on the time. Backtraces are left out: the port has none.
   With -tcp the client connects to a port of the machine, and an interrupt stops the server. *)

let jobs = ref 4
let limit = ref 120.
let dir = ref "sessions.out"
let shown = ref 20
let keep = ref false
let positions = ref 25
let tcp = ref false
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> "(no file)"
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

let json s =
  let b = Buffer.create (String.length s + 10) in
  Buffer.add_char b '"';
  String.iter (function '"' -> Buffer.add_string b "\\\"" | '\\' -> Buffer.add_string b "\\\\" | '\n' -> Buffer.add_string b "\\n" | '\r' -> Buffer.add_string b "\\r" | '\t' -> Buffer.add_string b "\\t" | c when Char.code c < 32 -> Printf.bprintf b "\\u%04x" (Char.code c) | c -> Buffer.add_char b c) s;
  Buffer.add_char b '"';
  Buffer.contents b

let has s p = try ignore (Str.search_forward (Str.regexp_string p) s 0); true with Not_found -> false

type client = { input : Unix.file_descr; output : Unix.file_descr; mutable data : string; mutable got : string list;  (** the newest first *) mutable id : int; until : float }

exception Stopped of string

(** Reads what is there; waits for it at most [t] seconds. *)
let receive c t =
  match Unix.select [ c.output ] [] [] t with
  | [], _, _ -> false
  | _ ->
      let b = Bytes.create 65536 in
      let n = Unix.read c.output b 0 65536 in
      if n = 0 then raise (Stopped "the server closed its output");
      c.data <- c.data ^ Bytes.sub_string b 0 n;
      let rec take () =
        let d = c.data in
        match Str.search_forward (Str.regexp_string "\r\n\r\n") d 0 with
        | exception Not_found -> ()
        | k ->
            let size =
              try
                ignore (Str.search_forward (Str.regexp "Content-Length: \\([0-9]+\\)") d 0);
                int_of_string (Str.matched_group 1 d)
              with Not_found -> raise (Stopped "no length")
            in
            if String.length d >= k + 4 + size then begin
              c.got <- String.sub d (k + 4) size :: c.got;
              c.data <- String.sub d (k + 4 + size) (String.length d - k - 4 - size);
              take ()
            end
      in
      take ();
      true

(** Waits for a message that [f] accepts, among those that came after [seen]. If [most] is given it waits only so long. *)
let rec wait ?most c seen f =
  let rec look l n = if n <= seen then false else match l with m :: r -> f m || look r (n - 1) | [] -> false in
  if not (look c.got (List.length c.got)) then begin
    let left = c.until -. Unix.gettimeofday () in
    if left <= 0. then raise (Stopped "timeout");
    let start = Unix.gettimeofday () in
    match most with
    | Some m when m <= 0. -> ()
    | _ ->
        ignore (receive c (min left 1.));
        wait ?most:(Option.map (fun m -> m -. (Unix.gettimeofday () -. start)) most) c seen f
  end

let send c m =
  let t = Printf.sprintf "Content-Length: %d\r\n\r\n%s" (String.length m) m in
  let rec go i = if i < String.length t then go (i + Unix.write_substring c.input t i (String.length t - i)) in
  try go 0 with Unix.Unix_error (Unix.EPIPE, _, _) -> raise (Stopped "the server closed its input")

let notify c m params = send c (Printf.sprintf "{\"jsonrpc\":\"2.0\",\"method\":%s,\"params\":%s}" (json m) params)

(** Sends a request and waits for the answer. *)
let request c m params =
  c.id <- c.id + 1;
  let seen = List.length c.got in
  send c (Printf.sprintf "{\"jsonrpc\":\"2.0\",\"id\":%d,\"method\":%s,\"params\":%s}" c.id (json m) params);
  let id = Printf.sprintf "\"id\":%d," c.id and last = Printf.sprintf "\"id\":%d}" c.id in
  wait c seen (fun a -> (not (has a "\"method\":")) && (has a id || has a last))

let quiet c = while receive c 0.8 do () done

let command c name args = request c "workspace/executeCommand" (Printf.sprintf "{\"command\":%s,\"arguments\":[%s]}" (json name) (String.concat "," args))
let range a b c d = Printf.sprintf "{\"start\":{\"line\":%d,\"character\":%d},\"end\":{\"line\":%d,\"character\":%d}}" a b c d

(** The part of a session where the server only answers, and the states while it proves something. *)
let session c file text =
  let uri = "file://" ^ file in
  let doc = Printf.sprintf "{\"uri\":%s}" (json uri) in
  let lines = Array.of_list (String.split_on_char '\n' text) in
  let n = Array.length lines in
  request c "initialize" (Printf.sprintf "{\"processId\":42,\"capabilities\":{},\"clientInfo\":{\"name\":\"sessions\"},\"rootUri\":null,\"initializationOptions\":{\"moduleSearchPaths\":[%s],\"decompositionDisjCases\":true}}" (json (Filename.dirname file)));
  notify c "initialized" "{}";
  notify c "textDocument/didOpen" (Printf.sprintf "{\"textDocument\":{\"uri\":%s,\"languageId\":\"tlaplus\",\"version\":1,\"text\":%s}}" (json uri) (json text));
  (* Lines with steps and theorems first, then others at equal distances. *)
  let steps = List.filter (fun i -> let l = String.trim lines.(i) in String.length l > 2 && (l.[0] = '<' || has l "THEOREM" || has l "LEMMA" || has l "PROOF" || has l "QED" || has l "BY ")) (List.init n Fun.id) in
  let pick k l = let m = List.length l in if m <= k then l else List.filteri (fun i _ -> i * k / m <> (i - 1) * k / m || i = 0) l in
  let places = List.sort_uniq compare (pick (!positions * 3 / 4) steps @ pick (!positions / 4) (List.init n Fun.id)) in
  let ask () =
    List.iter
      (fun i ->
        let l = lines.(i) in
        let first = let rec go k = if k < String.length l && l.[k] = ' ' then go (k + 1) else k in go 0 in
        let at = Printf.sprintf "{\"line\":%d,\"character\":%d}" i first in
        request c "textDocument/codeAction" (Printf.sprintf "{\"textDocument\":%s,\"range\":%s,\"context\":{\"diagnostics\":[]}}" doc (range i first i first));
        request c "textDocument/prepareRename" (Printf.sprintf "{\"textDocument\":%s,\"position\":%s}" doc at);
        request c "textDocument/rename" (Printf.sprintf "{\"textDocument\":%s,\"position\":%s,\"newName\":\"new\"}" doc at);
        command c "tlaplus.tlaps.currentProofStep.set.lsp" [ doc; range i first i first ])
      places
  in
  ask ();
  request c "textDocument/codeAction" (Printf.sprintf "{\"textDocument\":%s,\"range\":%s,\"context\":{\"diagnostics\":[]}}" doc (range 0 0 n 0));
  request c "textDocument/diagnostic" (Printf.sprintf "{\"textDocument\":%s}" doc);
  command c "tlaplus.tlaps.proofStepMarkers.fetch.lsp" [ doc ];
  command c "tlaplus.tlaps.moduleSearchPaths.updated.lsp" [ json (Filename.dirname file) ];
  command c "no.such.command" [];
  command c "tlaplus.tlaps.check-step.lsp" [ doc ];
  request c "textDocument/hover" (Printf.sprintf "{\"textDocument\":%s,\"position\":{\"line\":0,\"character\":0}}" doc);
  request c "no/such/method" "{}";
  notify c "$/setTrace" "{\"value\":\"verbose\"}";
  notify c "no/such/notification" "{}";
  quiet c;
  let prove version =
    let before = List.length c.got in
    command c "tlaplus.tlaps.check-step.lsp" [ Printf.sprintf "{\"uri\":%s,\"version\":%d}" (json uri) version; range 0 0 n 0 ];
    (* A module with errors is not proved, and nothing says so. *)
    wait ~most:30. c before (fun m -> has m "\"kind\":\"end\"");
    quiet c;
    before
  in
  let a = prove 1 in
  let a' = List.length c.got in
  ask ();
  let text = text ^ "\n" in
  let text = match Str.search_backward (Str.regexp "^====") text (String.length text - 1) with k -> String.sub text 0 k ^ "THEOREM StlaAdded == \\A x \\in {1, 2} : x = 1 \\/ x = 2\n<1>1. TRUE OBVIOUS\n<1>q. QED BY <1>1\n" ^ String.sub text k (String.length text - k) | exception Not_found -> text in
  notify c "textDocument/didChange" (Printf.sprintf "{\"textDocument\":{\"uri\":%s,\"version\":2},\"contentChanges\":[{\"text\":%s}]}" (json uri) (json text));
  ask ();
  quiet c;
  let b = prove 2 in
  let b' = List.length c.got in
  notify c "textDocument/didSave" (Printf.sprintf "{\"textDocument\":%s}" doc);
  notify c "textDocument/didClose" (Printf.sprintf "{\"textDocument\":%s}" doc);
  request c "textDocument/codeAction" (Printf.sprintf "{\"textDocument\":%s,\"range\":%s,\"context\":{\"diagnostics\":[]}}" doc (range 0 0 0 0));
  [ a, a'; b, b' ]

let states = [ "tlaplus/tlaps/proofStepMarkers"; "textDocument/publishDiagnostics"; "tlaplus/tlaps/currentProofStep" ]

(** The messages in order. Of the states in the given parts, only the last one of each kind. *)
let transcript c parts =
  let l = Array.of_list (List.rev c.got) in
  let last = Hashtbl.create 10 in
  let kind m = List.find_opt (fun s -> has m (json s)) states in
  let part i = List.find_opt (fun (a, b) -> i >= a && i < b) parts in
  Array.iteri (fun i m -> match part i, kind m with Some p, Some k -> Hashtbl.replace last (p, k) i | _ -> ()) l;
  let b = Buffer.create 100000 in
  (* The last states come after everything else. *)
  let tail (_, e) = List.iter (fun k -> Hashtbl.iter (fun ((_, e'), k') i -> if e' = e && k' = k then Buffer.add_string b (l.(i) ^ "\n")) last) states in
  Array.iteri
    (fun i m ->
      List.iter (fun (a, e) -> if e = i then tail (a, e)) parts;
      match part i, kind m with Some _, Some _ -> () | _ -> Buffer.add_string b (m ^ "\n"))
    l;
  List.iter (fun (a, e) -> if e = Array.length l then tail (a, e)) parts;
  Buffer.contents b

(** A port that nobody uses. *)
let free_port () =
  let s = Unix.socket ~cloexec:true Unix.PF_INET Unix.SOCK_STREAM 0 in
  Unix.bind s (Unix.ADDR_INET (Unix.inet_addr_loopback, 0));
  let n = match Unix.getsockname s with Unix.ADDR_INET (_, n) -> n | _ -> assert false in
  Unix.close s;
  n

(** Connects as soon as the server listens. *)
let rec connect port until =
  let s = Unix.socket ~cloexec:true Unix.PF_INET Unix.SOCK_STREAM 0 in
  match Unix.connect s (Unix.ADDR_INET (Unix.inet_addr_loopback, port)) with
  | () -> s
  | exception Unix.Unix_error (Unix.ECONNREFUSED, _, _) when Unix.gettimeofday () < until -> Unix.close s; Unix.sleepf 0.02; connect port until

let run program options input ~base =
  remove base;
  Sys.mkdir base 0o755;
  let work = Filename.concat base "w" in
  Sys.mkdir work 0o755;
  let from = Filename.dirname input in
  Array.iter (fun f -> if Filename.check_suffix f ".tla" then write (Filename.concat work f) (read (Filename.concat from f))) (Sys.readdir from);
  let start = Unix.gettimeofday () in
  let err = Unix.openfile (Filename.concat base "log") [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] 0o644 in
  let in_r, in_w = Unix.pipe ~cloexec:true () and out_r, out_w = Unix.pipe ~cloexec:true () in
  let steady = match Sys.getenv_opt "STLA_STEADY" with Some f -> [| "LD_PRELOAD=" ^ f |] | None -> [||] in
  let env = Array.concat [ [| "STLA_CALLS=" ^ Filename.concat base "calls" |]; steady; Unix.environment () ] in
  let port = if !tcp then free_port () else 0 in
  let how = if !tcp then [ "--port"; string_of_int port ] else [ "--stdio" ] in
  let pid = Unix.create_process_env program (Array.of_list ((program :: how) @ options)) env in_r out_w err in
  List.iter Unix.close [ in_r; out_w; err ];
  let in_w, out_r = if !tcp then (Unix.close in_w; Unix.close out_r; let s = connect port (start +. !limit) in s, s) else in_w, out_r in
  let c = { input = in_w; output = out_r; data = ""; got = []; id = 0; until = start +. !limit } in
  let parts, how = try session c (Filename.concat work (Filename.basename input)) (read input), "" with Stopped s -> [], s ^ "\n" | Unix.Unix_error (e, f, _) -> [], f ^ ": " ^ Unix.error_message e ^ "\n" in
  let parts, how = parts, ((if not !tcp then Unix.close in_w else try Unix.shutdown in_w Unix.SHUTDOWN_SEND with Unix.Unix_error (Unix.ENOTCONN, _, _) -> ()); try while receive c (max 0.1 (c.until -. Unix.gettimeofday ())) do () done; how ^ "it did not stop\n" with Stopped s -> how ^ s ^ "\n") in
  if !tcp then Unix.kill pid Sys.sigint;
  let rec ended () =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ -> if Unix.gettimeofday () > c.until then (Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); "killed") else (Unix.sleepf 0.002; ended ())
    | _, Unix.WEXITED n -> "exit " ^ string_of_int n
    | _, (Unix.WSIGNALED n | Unix.WSTOPPED n) -> "signal " ^ string_of_int n
  in
  let how = how ^ ended () ^ "\n" in
  Unix.close out_r;
  write (Filename.concat base "messages") (transcript c parts);
  write (Filename.concat base "end") how;
  List.length c.got, Unix.gettimeofday () -. start

(** Backtraces in messages are left out: the port has none. *)
let without_traces s =
  let start = Str.regexp "\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) " in
  let b = Buffer.create (String.length s) in
  let rec go i =
    match Str.search_forward start s i with
    | exception Not_found -> Buffer.add_substring b s i (String.length s - i)
    | j -> (
        Buffer.add_substring b s i (j - i);
        match Str.search_forward (Str.regexp_string "\\n") s j with k -> go (k + 2) | exception Not_found -> ())
  in
  go 0;
  Buffer.contents b

let plain a b s = List.fold_left (fun s (r, by) -> Str.global_replace (Str.regexp_string r) by s) s [ a, "RUN"; b, "RUN" ]

let one i reference port options input =
  let home p = Filename.dirname (Filename.dirname p) in
  let base side = Filename.concat !dir (Printf.sprintf "%d.%s" i side) in
  let n, ta = run reference options input ~base:(base "ref") in
  let _, tb = run port options input ~base:(base "prt") in
  let text side f = Str.global_replace (Str.regexp_string (home (if side = "ref" then reference else port))) "HOME" (plain (base "ref") (base "prt") (read (Filename.concat (base side) f))) in
  (* The provers run beside each other, so their order is not the same. *)
  let sorted side f = let s = without_traces (text side f) in if f = "calls" then String.concat "\n" (List.sort compare (String.split_on_char '\n' s)) else s in
  let diffs = List.filter (fun f -> sorted "ref" f <> sorted "prt" f) [ "messages"; "end"; "calls" ] in
  let verdict = if has (text "ref" "end") "timeout" then "slow" else if diffs = [] then "same" else "differ" in
  if verdict = "same" && not !keep then List.iter (fun s -> remove (base s)) [ "ref"; "prt" ];
  Printf.sprintf "%s\t%f\t%f\t%s\t%s\t%d" verdict ta tb input (String.concat ", " diffs) n

let () =
  Sys.set_signal Sys.sigpipe Sys.Signal_ignore;
  let rec options = function
    | "-j" :: n :: l -> jobs := int_of_string n; options l
    | "-t" :: n :: l -> limit := float_of_string n; options l
    | "-w" :: d :: l -> dir := (if Filename.is_relative d then Filename.concat (Sys.getcwd ()) d else d); options l
    | "-n" :: n :: l -> shown := int_of_string n; options l
    | "-l" :: n :: l -> positions := int_of_string n; options l
    | "-tcp" :: l -> tcp := true; options l
    | "-k" :: l -> keep := true; options l
    | l -> l
  in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: rest ->
      let rec split acc = function "--" :: l -> List.rev acc, l | a :: l -> split (a :: acc) l | [] -> prerr_endline "no files"; exit 2 in
      let args, files = split [] rest in
      let files = Array.of_list (if files = [ "-" ] then In_channel.input_lines stdin else files) in
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      let results w = Filename.concat !dir (Printf.sprintf "worker%d" w) in
      let pids =
        List.init !jobs (fun k ->
            flush_all ();
            match Unix.fork () with
            | 0 ->
                Out_channel.with_open_bin (results k) (fun oc ->
                    Array.iteri (fun i f -> if i mod !jobs = k then (output_string oc (string_of_int i ^ "\t" ^ one i reference port args f ^ "\n"); flush oc)) files);
                Unix._exit 0
            | pid -> pid)
      in
      List.iter (fun p -> ignore (Unix.waitpid [] p)) pids;
      let sums = Hashtbl.create 10 in
      let get k = try Hashtbl.find sums k with Not_found -> 0. in
      let add k x = Hashtbl.replace sums k (x +. get k) in
      let left = ref !shown in
      List.iter
        (fun k ->
          List.iter
            (fun l ->
              match String.split_on_char '\t' l with
              | [ i; v; ta; tb; f; d; n ] ->
                  (* Two servers that do not start say the same. *)
                  let v, d = if v = "same" && n = "0" then "differ", "neither of the servers said anything" else v, d in
                  add v 1.;
                  if v = "same" then (add "time ref" (float_of_string ta); add "time port" (float_of_string tb); add "messages" (float_of_string n))
                  else if !left > 0 then (decr left; Printf.printf "%s [%s]: %s %s\n" v i f d)
              | _ -> ())
            (String.split_on_char '\n' (read (results k))))
        (List.init !jobs Fun.id);
      Printf.printf "%d modules: %.0f the same, %.0f differ, %.0f did not end in %.0f s with the reference\n" (Array.length files) (get "same") (get "differ") (get "slow") !limit;
      Printf.printf "where they are the same: %.0f messages; reference %.1f s, port %.1f s\n" (get "messages") (get "time ref") (get "time port");
      exit (if get "same" +. get "slow" < float_of_int (Array.length files) then 1 else 0)
  | _ -> prerr_endline "sessions [-j JOBS] [-t SECONDS] [-w DIR] [-n SHOWN] [-k] [-l POSITIONS] REFERENCE PORT OPTIONS... -- MODULES..."; exit 2
