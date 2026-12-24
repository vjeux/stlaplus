(* Runs tlapm and its port on the same modules and compares everything: what they write, how they end, how they call the
   provers, and the files they leave behind.

   proofs [-j JOBS] [-t SECONDS] [-w DIR] [-n SHOWN] [-k] REFERENCE PORT OPTIONS... -- FILES...

   Each run gets a directory of its own with the modules that lie beside the input. OPTIONS are those of tlapm; {} stands
   for the input and {m} for the name of its module. {then} stands between the options of several runs in the same
   directory. The option {test} means: what the lines "command:" and "flags:" at the end of the input say, as tlapm's own
   tests do it. -k keeps the directories of runs that are the same.

   The variables of `prover.ml` say where the provers are; STLA_STEADY is the library made of `steady.c`. *)

let jobs = ref 8
let limit = ref 600.
let dir = ref "proofs.out"
let shown = ref 20
let keep = ref false
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> "(no file)"
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)

let rec remove f =
  match Unix.lstat f with
  | { Unix.st_kind = Unix.S_DIR; _ } -> Array.iter (fun x -> remove (Filename.concat f x)) (Sys.readdir f); Unix.rmdir f
  | _ -> Sys.remove f
  | exception Unix.Unix_error _ -> ()

(** All files below a directory, as paths from there. *)
let rec files dir sub =
  let here = if sub = "" then dir else Filename.concat dir sub in
  let l = Sys.readdir here in
  Array.sort compare l;
  List.concat_map
    (fun f ->
      let p = if sub = "" then f else Filename.concat sub f in
      if (Unix.lstat (Filename.concat dir p)).Unix.st_kind = Unix.S_DIR then files dir p else [ p ])
    (Array.to_list l)

let starts p s = String.length s >= String.length p && String.sub s 0 (String.length p) = p
let after p s = String.sub s (String.length p) (String.length s - String.length p)

(** What the end of a test says: its commands, or options to add. *)
let test_lines input =
  let rec last acc = function [] -> List.rev acc | l :: r -> if starts "====" l then last [] r else last (l :: acc) r in
  let l = last [] (List.map (fun l -> if l <> "" && l.[String.length l - 1] = '\r' then String.sub l 0 (String.length l - 1) else l) (String.split_on_char '\n' (read input))) in
  let pick p = List.filter_map (fun l -> if starts p l then Some (after p l) else None) l in
  pick "command: ", pick "stretch: ", pick "flags: "

let commands options input =
  let file = Filename.basename input in
  let q = Filename.quote in
  if List.mem "{test}" options then begin
    let options = String.concat " " (List.map q (List.filter (( <> ) "{test}") options)) in
    let cmds, stretch, flags = test_lines input in
    let stretch = match stretch with s :: _ -> s | [] -> "5" in
    let start = Printf.sprintf "TLAPM=\"$PROGRAM --threads 1 %s\"; FILE=%s; STRETCH=%s\n" options (q file) (q stretch) in
    if cmds = [] then [ start ^ Printf.sprintf "${TLAPM} --toolbox 0 0 --nofp %s ${FILE} --stretch ${STRETCH} --debug=tempfiles" (String.concat " " flags) ]
    else List.map (fun c -> start ^ c) cmds
  end
  else begin
    let rec split acc = function "{then}" :: l -> List.rev acc :: split [] l | o :: l -> split (o :: acc) l | [] -> [ List.rev acc ] in
    List.map (fun l -> "$PROGRAM " ^ String.concat " " (List.map (fun o -> if o = "{}" then q file else if o = "{<}" then "< " ^ q file else q (Str.global_replace (Str.regexp_string "{m}") (Filename.remove_extension file) o)) l)) (split [] options)
  end

let run program options input ~base =
  remove base;
  Sys.mkdir base 0o755;
  let work = Filename.concat base "w" in
  Sys.mkdir work 0o755;
  let from = Filename.dirname input in
  let given = List.filter (fun f -> Filename.check_suffix f ".tla") (Array.to_list (Sys.readdir from)) in
  List.iter (fun f -> write (Filename.concat work f) (read (Filename.concat from f))) given;
  let flags = [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] in
  let start = Unix.gettimeofday () in
  let ends = Buffer.create 10 in
  List.iteri
    (fun i cmd ->
      let left = !limit -. (Unix.gettimeofday () -. start) in
      let out = Unix.openfile (Printf.sprintf "%s/out%d" base i) flags 0o644 and err = Unix.openfile (Printf.sprintf "%s/err%d" base i) flags 0o644 in
      let null = Unix.openfile "/dev/null" [ Unix.O_RDONLY ] 0 in
      let steady = match Sys.getenv_opt "STLA_STEADY" with Some f -> [| "LD_PRELOAD=" ^ f |] | None -> [||] in
      let env = Array.concat [ [| "PROGRAM=" ^ program; "STLA_CALLS=" ^ Filename.concat base "calls" |]; steady; Unix.environment () ] in
      flush_all ();
      let pid =
        match Unix.fork () with
        | 0 ->
            Sys.chdir work;
            ignore (Unix.setsid ());
            Unix.dup2 null Unix.stdin;
            Unix.dup2 out Unix.stdout;
            Unix.dup2 err Unix.stderr;
            (try Unix.execve "/bin/sh" [| "/bin/sh"; "-c"; cmd |] env with _ -> Unix._exit 126)
        | pid -> pid
      in
      List.iter Unix.close [ out; err; null ];
      let begin_ = Unix.gettimeofday () in
      let rec wait () =
        match Unix.waitpid [ Unix.WNOHANG ] pid with
        | 0, _ -> if Unix.gettimeofday () -. begin_ > left then (Unix.kill (-pid) Sys.sigkill; ignore (Unix.waitpid [] pid); "timeout") else (Unix.sleepf 0.002; wait ())
        | _, Unix.WEXITED n -> "exit " ^ string_of_int n
        | _, Unix.WSIGNALED n -> "signal " ^ string_of_int n
        | _, Unix.WSTOPPED n -> "stopped " ^ string_of_int n
      in
      Buffer.add_string ends (wait () ^ "\n"))
    (commands options input);
  write (Filename.concat base "end") (Buffer.contents ends);
  Unix.gettimeofday () -. start

let count p s =
  let n = String.length p in
  let rec go i k = match String.index_from_opt s i p.[0] with Some j when j + n <= String.length s -> if String.sub s j n = p then go (j + n) (k + 1) else go (j + 1) k | _ -> k in
  go 0 0

(** The places of the two programs are the only thing that may differ. Backtraces are left out: the port has none. *)
let plain programs s =
  let s = List.fold_left (fun s (r, by) -> Str.global_replace r by s) s programs in
  let trace = Str.regexp "^\\(Raised at\\|Re-raised at\\|Called from\\|Raised by primitive operation at\\) .*\n" in
  Str.global_replace trace "" s

let one i reference port options input =
  let base side = Filename.concat !dir (Printf.sprintf "%d.%s" i side) in
  let ta = run reference options input ~base:(base "ref") in
  let tb = run port options input ~base:(base "prt") in
  let root p = Filename.dirname (Filename.dirname p) in
  let place p by = Str.regexp_string p, by in
  let texts = [ place (base "ref") "RUN"; place (base "prt") "RUN"; place (root reference) "ROOT"; place (root port) "ROOT" ] in
  let la = files (base "ref") "" and lb = files (base "prt") "" in
  let all = List.sort_uniq compare (la @ lb) in
  let diffs = List.filter (fun f -> plain texts (read (Filename.concat (base "ref") f)) <> plain texts (read (Filename.concat (base "prt") f))) all in
  let stop side = count "timeout" (read (Filename.concat (base side) "end")) > 0 in
  let verdict = match stop "ref", stop "prt" with true, true -> "both" | true, false -> "ref" | false, true -> "port" | _ -> if diffs = [] then "same" else "differ" in
  let sum p f = List.fold_left (fun n x -> if starts f x then n + count p (read (Filename.concat (base "ref") x)) else n) 0 la in
  let calls = sum "\n" "calls" and proved = sum "@!!status:proved" "err" and failed = sum "@!!status:failed" "err" and trivial = sum "@!!status:trivial" "err" in
  if verdict = "same" && not !keep then List.iter (fun s -> remove (base s)) [ "ref"; "prt" ];
  Printf.sprintf "%s\t%f\t%f\t%s\t%s\t%d\t%d\t%d\t%d\t%d" verdict ta tb input (String.concat ", " diffs) calls proved failed trivial (List.length la)

let () =
  let rec options = function
    | "-j" :: n :: l -> jobs := int_of_string n; options l
    | "-t" :: n :: l -> limit := float_of_string n; options l
    | "-w" :: d :: l -> dir := (if Filename.is_relative d then Filename.concat (Sys.getcwd ()) d else d); options l
    | "-n" :: n :: l -> shown := int_of_string n; options l
    | "-k" :: l -> keep := true; options l
    | l -> l
  in
  match options (List.tl (Array.to_list Sys.argv)) with
  | reference :: port :: rest ->
      let rec split acc = function "--" :: l -> List.rev acc, l | a :: l -> split (a :: acc) l | [] -> prerr_endline "no files"; exit 2 in
      let args, files = split [] rest in
      let files = Array.of_list (if files = [ "-" ] then In_channel.input_lines stdin else files) in
      if not (Sys.file_exists !dir) then Sys.mkdir !dir 0o755;
      let n = Array.length files in
      let results w = Filename.concat !dir (Printf.sprintf "worker%d" w) in
      (* The files are given out one after the other: a pipe holds their numbers. *)
      let r, w = Unix.pipe () in
      let pids =
        List.init !jobs (fun k ->
            flush_all ();
            match Unix.fork () with
            | 0 ->
                Unix.close w;
                let b = Bytes.create 8 in
                Out_channel.with_open_bin (results k) (fun oc ->
                    while Unix.read r b 0 8 = 8 do
                      let i = int_of_string (String.trim (Bytes.to_string b)) in
                      output_string oc (string_of_int i ^ "\t" ^ one i reference port args files.(i) ^ "\n");
                      flush oc
                    done);
                Unix._exit 0
            | pid -> pid)
      in
      Unix.close r;
      Array.iteri (fun i _ -> ignore (Unix.write_substring w (Printf.sprintf "%8d" i) 0 8)) files;
      Unix.close w;
      List.iter (fun p -> ignore (Unix.waitpid [] p)) pids;
      let sums = Hashtbl.create 10 in
      let get k = try Hashtbl.find sums k with Not_found -> 0. in
      let add k x = Hashtbl.replace sums k (x +. get k) in
      let worst = ref (0., "") and left = ref !shown in
      let lines = List.concat_map (fun k -> List.filter (( <> ) "") (String.split_on_char '\n' (read (results k)))) (List.init !jobs Fun.id) in
      let lines = List.sort (fun a b -> compare (int_of_string (List.hd (String.split_on_char '\t' a))) (int_of_string (List.hd (String.split_on_char '\t' b)))) lines in
      List.iter
        (fun l ->
          match String.split_on_char '\t' l with
          | [ i; v; ta; tb; f; d; calls; proved; failed; trivial; nfiles ] ->
              let ta = float_of_string ta and tb = float_of_string tb in
              add v 1.;
              if v = "same" then begin
                add "time ref" ta;
                add "time port" tb;
                List.iter (fun (k, x) -> add k (float_of_string x)) [ "calls", calls; "proved", proved; "failed", failed; "trivial", trivial; "files", nfiles ];
                if tb /. (ta +. 0.05) > fst !worst then worst := tb /. (ta +. 0.05), Printf.sprintf "%s (%.2f s, port %.2f s)" f ta tb
              end
              else if v <> "both" && !left > 0 then (decr left; Printf.printf "%s [%s]: %s %s\n" v i f d)
          | _ -> print_endline ("? " ^ l))
        lines;
      Printf.printf "%d inputs, %d results: %.0f the same, %.0f differ; did not end in %.0f s: %.0f with both, %.0f only with the reference, %.0f only with the port\n" n (List.length lines) (get "same") (get "differ") !limit (get "both") (get "ref") (get "port");
      Printf.printf "where they are the same: %.0f calls of provers, %.0f files; messages: %.0f proved, %.0f failed, %.0f trivial; reference %.1f s, port %.1f s; slowest in proportion: %s\n" (get "calls") (get "files") (get "proved") (get "failed") (get "trivial") (get "time ref") (get "time port") (snd !worst);
      exit (if get "same" +. get "both" < float_of_int n then 1 else 0)
  | _ -> prerr_endline "proofs [-j JOBS] [-t SECONDS] [-w DIR] [-n SHOWN] REFERENCE PORT OPTIONS... -- FILES..."; exit 2
