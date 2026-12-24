(* Stands in for the provers while tlapm is checked. It is called under the name of a prover, notes how it was called and
   what its input was, and answers what the real prover answers. Answers are kept: the same input gets the same answer, at
   once, so two programs that send the same see the same.

   STLA_PROVERS  directory with the real provers; the answer of one that is not there is "unknown"
   STLA_ANSWERS  directory for the answers
   STLA_CALLS    file to which the calls are added
   STLA_LIMIT    seconds after which the real prover is stopped; what it wrote until then is its answer
   STLA_HANG     if this is set and the input has it, there is never an answer
   STLA_HUNG     file to which the numbers of processes are added that wait in this way *)

let env n = try Sys.getenv n with Not_found -> prerr_endline ("prover: no " ^ n); exit 2
let read f = In_channel.with_open_bin f In_channel.input_all
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

(** The random part of the names of tlapm's files. *)
let temp = Str.regexp "tlapm_[0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f][0-9a-f]"
let plain s = Str.global_replace temp "tlapm_XXXXXX" s

(** The place of this installation, and the directory in which the program runs. Both stand in theories and in what Isabelle says. *)
let root = match Str.search_forward (Str.regexp_string "/lib/tlapm/") Sys.executable_name 0 with i -> String.sub Sys.executable_name 0 i | exception Not_found -> Sys.executable_name
let here = Sys.getcwd ()
let without_places s = s |> Str.global_replace (Str.regexp_string here) "@@HERE@@" |> Str.global_replace (Str.regexp_string root) "@@ROOT@@"
let with_places s = s |> Str.global_replace (Str.regexp_string "@@HERE@@") (String.concat "\\\\" (String.split_on_char '\\' here)) |> Str.global_replace (Str.regexp_string "@@ROOT@@") root

let run cmd args input out err limit =
  let flags = [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] in
  let o = Unix.openfile out flags 0o644 and e = Unix.openfile err flags 0o644 in
  let i = Unix.openfile input [ Unix.O_RDONLY ] 0 in
  let start = Unix.gettimeofday () in
  let pid = Unix.create_process cmd (Array.append [| cmd |] args) i o e in
  List.iter Unix.close [ i; o; e ];
  let rec wait () =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ -> if Unix.gettimeofday () -. start > limit then (Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); 124) else (Unix.sleepf 0.002; wait ())
    | _, Unix.WEXITED n -> n
    | _ -> 125
  in
  wait ()

let () =
  let name = Filename.basename Sys.argv.(0) in
  let args = Array.sub Sys.argv 1 (Array.length Sys.argv - 1) in
  let answers = env "STLA_ANSWERS" in
  let line = String.concat " " (Array.to_list args) in
  (* The names of the files, which can stand inside of an argument. *)
  let files = List.filter_map (function Str.Delim f when Sys.file_exists f -> Some f | _ -> None) (Str.full_split (Str.regexp "[^ \"\\\\(]*tlapm_[0-9a-f]+\\.[a-z0-9]+") line) in
  (* Isabelle gets the name of a theory, inside of a command, without the end of the file's name. *)
  let files =
    match Str.search_forward (Str.regexp "use_thy \"\\([^\"]*\\)\"") line 0 with
    | exception Not_found -> files
    | _ ->
        let f = Str.matched_group 1 line ^ ".thy" in
        if Sys.file_exists f then files @ [ f ] else (prerr_endline ("prover: there is no theory " ^ f); exit 2)
  in
  let input = if name = "ls4" then In_channel.input_all stdin else "" in
  let asks_version = files = [] && name <> "ls4" in
  let contents = List.map read files in
  let real_name = match contents with s :: _ -> ( try ignore (Str.search_forward temp s 0); Str.matched_string s with Not_found -> "") | [] -> "" in
  (match Sys.getenv_opt "STLA_HANG" with
  | Some w when List.exists (fun s -> try ignore (Str.search_forward (Str.regexp_string w) s 0); true with Not_found -> false) (input :: contents) ->
      let oc = open_out_gen [ Open_append; Open_creat; Open_binary ] 0o644 (env "STLA_HUNG") in
      output_string oc (string_of_int (Unix.getpid ()) ^ "\n");
      close_out oc;
      while true do Unix.sleep 1000 done
  | _ -> ());
  let line = plain (List.fold_left (fun l f -> Str.global_replace (Str.regexp_string f) (Filename.basename f) l) line files) in
  let line = Str.global_replace (Str.regexp "\"[^\"]*/Isabelle-install") "\"Isabelle-install" line in
  let text = Printf.sprintf "%s %s\n%s" name line (without_places (plain (String.concat "\n" (contents @ [ input ])))) in
  let key = Filename.concat answers (name ^ "-" ^ Digest.to_hex (Digest.string text)) in
  if not (Sys.file_exists (key ^ ".code")) then begin
    let t = Printf.sprintf "%s.%d" key (Unix.getpid ()) in
    write (t ^ ".in") input;
    let real = Filename.concat (env "STLA_PROVERS") name in
    let code =
      if Sys.file_exists real then run real args (t ^ ".in") (t ^ ".o") (t ^ ".e") (float_of_string (env "STLA_LIMIT"))
      else (write (t ^ ".o") "unknown\n"; write (t ^ ".e") ""; 1)
    in
    (* Another process may have asked the same in the meantime. The first answer stays, so that nobody sees two. *)
    let lock = Unix.openfile (Filename.concat answers "lock") [ Unix.O_WRONLY; Unix.O_CREAT ] 0o644 in
    Unix.lockf lock Unix.F_LOCK 0;
    if not (Sys.file_exists (key ^ ".code")) then begin
      let keep from ext = write (t ^ ".n") (without_places (plain (read (t ^ from)))); Sys.rename (t ^ ".n") (key ^ ext) in
      keep ".o" ".out";
      keep ".e" ".err";
      write (t ^ ".n") text;
      Sys.rename (t ^ ".n") (key ^ ".in");
      write (t ^ ".n") (string_of_int code);
      Sys.rename (t ^ ".n") (key ^ ".code")
    end;
    Unix.close lock;
    List.iter (fun e -> Sys.remove (t ^ e)) [ ".in"; ".o"; ".e" ]
  end;
  if not asks_version then begin
    let oc = open_out_gen [ Open_append; Open_creat; Open_binary ] 0o644 (env "STLA_CALLS") in
    output_string oc (Filename.basename key ^ "\n");
    close_out oc
  end;
  let back s = with_places @@ if real_name = "" then s else Str.global_replace (Str.regexp_string "tlapm_XXXXXX") real_name s in
  print_string (back (read (key ^ ".out")));
  prerr_string (back (read (key ^ ".err")));
  exit (int_of_string (String.trim (read (key ^ ".code"))))
