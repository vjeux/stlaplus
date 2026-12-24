(* Times that are no numbers, too large or less than 0, for the functions of the system. *)
let l = [ nan; infinity; neg_infinity; 1e300; -1e300; -1.; -0.; 0.; 1e-9; 0.5; 9.3e18; -9.3e18; 9.2e18; 1e17; 6.7768036996415998e16; 6.77e16; 253402300800.; 1e9; -1e9; 1.9999999 ]

let test name f x = Printf.printf "%s %h: %s\n" name x (try f x with Unix.Unix_error (e, f, a) -> Printf.sprintf "%s %s %S" (Unix.error_message e) f a | e -> Printexc.to_string e)
let tm (t : Unix.tm) = Printf.sprintf "%d-%d-%d %d:%d:%d day %d, %d of the year, %b" t.tm_year t.tm_mon t.tm_mday t.tm_hour t.tm_min t.tm_sec t.tm_wday t.tm_yday t.tm_isdst
let timer (t : Unix.interval_timer_status) = Printf.sprintf "%.0f %.0f" t.it_interval (t.it_value /. 1000.)

let () =
  List.iter
    (fun x ->
      test "gmtime" (fun x -> tm (Unix.gmtime x)) x;
      test "localtime" (fun x -> tm (Unix.localtime x)) x;
      test "timer" (fun x -> ignore (Unix.setitimer ITIMER_REAL { it_interval = 0.; it_value = x }); timer (Unix.setitimer ITIMER_REAL { it_interval = 0.; it_value = 0. })) (if x >= 0. && x < 1000. then x +. 1000. else x);
      test "interval" (fun x -> ignore (Unix.setitimer ITIMER_REAL { it_interval = x; it_value = 0. }); timer (Unix.setitimer ITIMER_REAL { it_interval = 0.; it_value = 0. })) x;
      (* One end of a pipe is ready at once, so that nothing waits. *)
      if x < 0. || x > 0. || x <> x then begin
        let r, w = Unix.pipe () in
        test "select" (fun x -> match Unix.select [ r ] [ w ] [] x with a, b, c -> Printf.sprintf "%d %d %d" (List.length a) (List.length b) (List.length c)) x;
        Unix.close r; Unix.close w
      end)
    l;
  let t y mo d h = { Unix.tm_sec = 0; tm_min = 0; tm_hour = h; tm_mday = d; tm_mon = mo; tm_year = y; tm_wday = 0; tm_yday = 0; tm_isdst = false } in
  List.iter
    (fun x -> test "mktime" (fun _ -> let f, r = Unix.mktime x in Printf.sprintf "%h %s" f (tm r)) (float_of_int x.Unix.tm_year))
    [ t 70 0 1 0; t 124 1 30 25; t 99 11 31 23; t 0 0 0 0; t (-2000) 13 40 (-5); t max_int 0 1 0; t 2147483647 11 31 0; t (-2147483648) 0 1 0; t 124 max_int 1 0; t 124 0 min_int 0; t 69 11 31 23 ]
