(* Whether a prover can outlive the command to stop it. tlapm starts a shell, and that starts the prover. Who stops the shell while it is just doing that
   has to stop the prover, too.

   stopped [-n N] [-j JOBS] [-w DIR] [-p PROVER] TLAPM...

   For some delays, N times each: tlapm gets a theorem whose prover never answers (see STLA_HANG in `prover.ml`), and `kill` so many milliseconds after it has
   begun. Everything that a run starts has a mark in its environment. Who still has it when tlapm is over was left alone. It is ended then, and counted.
   In how many runs there was a prover at all is said as well: a zero is worth nothing without that. Only for Linux, because it reads /proc. The variables of
   `prover.ml` have to be set. *)

let count = ref 20 and jobs = ref 16 and dir = ref "stopped.out" and prover = ref "Zenon"
let delays = [ 0.; 0.002; 0.004; 0.006; 0.008; 0.01; 0.02; 0.05 ]
let read f = try In_channel.with_open_bin f In_channel.input_all with Sys_error _ -> ""
let write f s = Out_channel.with_open_bin f (fun oc -> output_string oc s)
let has s what = try ignore (Str.search_forward (Str.regexp_string what) s 0); true with Not_found -> false

(** The processes with this mark. *)
let marked mark =
  Array.to_list (Sys.readdir "/proc") |> List.filter_map int_of_string_opt
  |> List.filter (fun p -> List.mem mark (String.split_on_char '\000' (read (Printf.sprintf "/proc/%d/environ" p))))

(** One run: how many were left alone, and whether there was a prover. *)
let run tlapm delay base =
  ignore (Sys.command (Filename.quote_command "rm" [ "-rf"; base ]));
  ignore (Sys.command (Filename.quote_command "mkdir" [ "-p"; base ]));
  let file = Filename.concat base in
  write (file "Hang.tla") ("---- MODULE Hang ----\nEXTENDS TLAPS\nTHEOREM \"HANGS\" = \"x\" BY " ^ !prover ^ "\n====\n");
  let mark = Printf.sprintf "STLA_RUN=%d.%s" (Unix.getpid ()) base in
  let env = Array.append [| mark; "STLA_CALLS=" ^ file "calls"; "STLA_HANG=HANGS"; "STLA_HUNG=" ^ file "hung" |] (Unix.environment ()) in
  let r, w = Unix.pipe ~cloexec:true () in
  let out = Unix.openfile (file "out") [ Unix.O_WRONLY; Unix.O_CREAT; Unix.O_TRUNC ] 0o644 in
  Sys.chdir base;
  let pid = Unix.create_process_env tlapm [| tlapm; "--toolbox"; "0"; "0"; "--toolbox-vsn"; "2"; "--threads"; "1"; "--nofp"; "Hang.tla" |] env r out out in
  List.iter Unix.close [ r; out ];
  let start = Unix.gettimeofday () in
  while (not (has (read (file "out")) "status:to be proved")) && Unix.gettimeofday () -. start < 60. do Unix.sleepf 0.0005 done;
  Unix.sleepf delay;
  (try ignore (Unix.write_substring w "kill\n" 0 5) with Unix.Unix_error _ -> ());
  let rec wait () =
    match Unix.waitpid [ Unix.WNOHANG ] pid with
    | 0, _ when Unix.gettimeofday () -. start > 90. -> Unix.kill pid Sys.sigkill; ignore (Unix.waitpid [] pid); failwith "tlapm did not end"
    | 0, _ -> Unix.sleepf 0.002; wait ()
    | _ -> ()
  in
  wait ();
  Unix.close w;
  Unix.sleepf 0.3;
  let left = marked mark in
  List.iter (fun p -> try Unix.kill p Sys.sigkill with Unix.Unix_error _ -> ()) left;
  List.length left, read (file "hung") <> ""

let () =
  let rec options = function
    | "-n" :: n :: l -> count := int_of_string n; options l
    | "-j" :: n :: l -> jobs := int_of_string n; options l
    | "-w" :: d :: l -> dir := d; options l
    | "-p" :: p :: l -> prover := p; options l
    | l -> l
  in
  Sys.set_signal Sys.sigpipe Sys.Signal_ignore;
  (* tlapm stops its provers with this signal. Who was started with `nohup` ignores it, and so would all of them. *)
  Sys.set_signal Sys.sighup Sys.Signal_default;
  match options (List.tl (Array.to_list Sys.argv)) with
  | [] -> prerr_endline "stopped [-n N] [-j JOBS] [-w DIR] [-p PROVER] TLAPM..."; exit 2
  | programs ->
      let absolute p = if Filename.is_relative p then Filename.concat (Sys.getcwd ()) p else p in
      dir := absolute !dir;
      let bad = ref 0 in
      List.iter (fun p ->
          let tlapm = absolute p in
          if not (Sys.file_exists tlapm) then failwith ("there is no " ^ tlapm);
          Printf.printf "%s\n%!" p;
          List.iteri (fun i delay ->
              let result k = Filename.concat !dir (Printf.sprintf "%d.%d.result" i k) in
              ignore (Sys.command (Filename.quote_command "mkdir" [ "-p"; !dir ]));
              let workers =
                List.init !jobs (fun j ->
                    match Unix.fork () with
                    | 0 ->
                        (try
                           for k = 0 to !count - 1 do
                             if k mod !jobs = j then
                               let left, there = run tlapm delay (Filename.concat !dir (Printf.sprintf "%d.%d" i k)) in
                               write (result k) (Printf.sprintf "%d %b" left there)
                           done
                         with e -> prerr_endline (Printexc.to_string e); Unix._exit 1);
                        Unix._exit 0
                    | pid -> pid)
              in
              let fine = List.for_all (fun pid -> snd (Unix.waitpid [] pid) = Unix.WEXITED 0) workers in
              if not fine then failwith "a run could not be made";
              let all = List.init !count (fun k -> Scanf.sscanf (read (result k)) "%d %B" (fun left there -> left, there)) in
              let left = List.length (List.filter (fun (n, _) -> n > 0) all) and there = List.length (List.filter snd all) in
              bad := !bad + left;
              Printf.printf "  %4.0f ms: a prover in %d of %d runs, left alone in %d\n%!" (delay *. 1000.) there !count left)
            delays)
        programs;
      ignore (Sys.command (Filename.quote_command "rm" [ "-rf"; !dir ]));
      exit (if !bad = 0 then 0 else 1)
