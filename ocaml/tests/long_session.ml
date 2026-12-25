(* One long session with tlapm's language server and with its port: many requests, all answers the same, and the memory of both.

   long_session [-n REQUESTS] [-w DIR] REFERENCE PORT

   The scheduler of the server goes from one fiber to the next by calls that are the last thing a function does. If only one of them is
   no jump, the stack grows with every message. The port collects everything for the first time when 32 MB are old, so its memory
   grows for a while in any case. It is too much if it is over 100 MB more than the original's. *)

let requests = ref 100_000
let dir = ref "long_session.out"

let text = "---- MODULE Long ----\nEXTENDS Naturals\nVARIABLE x\nInit == x = 0\nNext == x' = x + 1\nTHEOREM T == Init => x \\in Nat\nBY DEF Init\n====\n"

(** The memory of a process in MB, from what Linux says about it. *)
let memory pid =
  let s = In_channel.with_open_bin (Printf.sprintf "/proc/%d/status" pid) In_channel.input_all in
  ignore (Str.search_forward (Str.regexp "VmRSS:[ \t]*\\([0-9]+\\)") s 0);
  int_of_string (Str.matched_group 1 s) / 1024

(** OCaml has numbers of its own for signals: -11 is SIGTERM. *)
let signal_name n =
  match List.assoc_opt n Sys.[ sigsegv, "SIGSEGV"; sigterm, "SIGTERM"; sigkill, "SIGKILL"; sigabrt, "SIGABRT"; sigbus, "SIGBUS"; sigpipe, "SIGPIPE" ] with
  | Some s -> s
  | None -> Printf.sprintf "OCaml's signal %d" n

let session server =
  let log = Unix.openfile (Filename.concat !dir "errors") [ O_WRONLY; O_CREAT; O_TRUNC ] 0o644 in
  let in_read, in_write = Unix.pipe ~cloexec:true () and out_read, out_write = Unix.pipe ~cloexec:true () in
  let pid = Unix.create_process server [| server; "--stdio" |] in_read out_write log in
  Unix.close in_read; Unix.close out_write; Unix.close log;
  let to_server = Unix.out_channel_of_descr in_write and from_server = Unix.in_channel_of_descr out_read in
  let send m = Printf.fprintf to_server "Content-Length: %d\r\n\r\n%s" (String.length m) m in
  let receive () =
    let rec size n =
      match String.trim (input_line from_server) with
      | "" -> n
      | l -> size (try Scanf.sscanf l "Content-Length: %d" Fun.id with Scanf.Scan_failure _ -> n)
    in
    really_input_string from_server (size 0)
  in
  let seen = Buffer.create 100 and used = ref [] in
  (* Messages without a number are none of our answers. *)
  let rec answer n =
    let m = receive () in
    if (try ignore (Str.search_forward (Str.regexp (Printf.sprintf "\"id\":%d[,}]" n)) m 0); true with Not_found -> false) then Buffer.add_string seen (Digest.string m) else answer n
  in
  let uri = "file:///long/Long.tla" in
  let request n name rest = send (Printf.sprintf {|{"jsonrpc":"2.0","id":%d,"method":"%s","params":{"textDocument":{"uri":"%s"}%s}}|} n name uri rest) in
  let finish () =
    (try Unix.kill pid Sys.sigkill with Unix.Unix_error _ -> ());
    let _, status = Unix.waitpid [] pid in
    close_out_noerr to_server; close_in_noerr from_server;
    status
  in
  match
    send {|{"jsonrpc":"2.0","id":0,"method":"initialize","params":{"processId":null,"rootUri":null,"capabilities":{}}}|};
    flush to_server;
    answer 0;
    (* It names the directory of the installation. *)
    Buffer.clear seen;
    send {|{"jsonrpc":"2.0","method":"initialized","params":{}}|};
    send (Printf.sprintf {|{"jsonrpc":"2.0","method":"textDocument/didOpen","params":{"textDocument":{"uri":"%s","languageId":"tlaplus","version":1,"text":%S}}}|} uri text);
    for n = 1 to !requests do
      (match n mod 3 with
      | 0 -> request n "textDocument/documentSymbol" ""
      | 1 -> request n "textDocument/codeAction" {|,"range":{"start":{"line":6,"character":0},"end":{"line":6,"character":2}},"context":{"diagnostics":[]}|}
      | _ -> request n "textDocument/diagnostic" "");
      flush to_server;
      answer n;
      if n mod (max 1 (!requests / 5)) = 0 then used := memory pid :: !used
    done
  with
  | () -> ignore (finish ()); Ok (Buffer.contents seen, List.rev !used)
  | exception (End_of_file | Sys_error _) ->
      Unix.sleepf 0.2;
      Error (Printf.sprintf "ended after %d answers%s" (Buffer.length seen / 16) (match finish () with WEXITED n -> Printf.sprintf ", exit code %d" n | WSIGNALED n | WSTOPPED n -> ", " ^ signal_name n))

let () =
  let servers = ref [] in
  Arg.parse [ "-n", Set_int requests, "REQUESTS"; "-w", Set_string dir, "DIR" ] (fun s -> servers := !servers @ [ s ]) "long_session [-n REQUESTS] [-w DIR] REFERENCE PORT";
  Sys.set_signal Sys.sigpipe Sys.Signal_ignore;
  if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
  let show name = function
    | Ok (_, l) -> Printf.printf "%s: %d answers; memory in MB after each fifth of them: %s\n%!" name !requests (String.concat ", " (List.map string_of_int l))
    | Error e -> Printf.printf "%s: %s\n%!" name e
  in
  match !servers with
  | [ a; b ] ->
      let x = session a in
      show "original" x;
      let y = session b in
      show "port" y;
      (match x, y with
      | Ok (s, l), Ok (t, m) ->
          let last l = List.nth l (List.length l - 1) in
          let same = String.equal s t and grows = last m > last l + 100 in
          print_endline (if same then "all answers are the same" else "the answers DIFFER");
          if grows then print_endline "the port GROWS";
          exit (if same && not grows then 0 else 1)
      | _ -> exit 1)
  | _ -> prerr_endline "two servers are needed"; exit 2
