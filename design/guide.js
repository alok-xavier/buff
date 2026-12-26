// Form guide text. Every guide was compared with the source named in it: the ACE Exercise Library (acefitness.org),
// the NASM exercise library (nasm.org), ExRx.net, and two NSCA articles (nsca.com: "Face Pull (Machine)" and
// "Resistance training progressions: pulls and rows"). Where a source says nothing, the line is standard gym guidance.
//
// `think` is one picture to hold in your head. Big lifts point at the floor or the bar, small ones at the muscle: studies found the first
// helps strength and the second muscle growth (Schoenfeld 2018, pubmed 29533715; review PMC8622562; small studies, so a lean, not a law).
// Many come from lifters' threads: reddit.com/r/workout/comments/1xkxrpr, r/Fitness/comments/5f0dml, r/naturalbodybuilding/comments/102a4ej.
// `tips` say where they come from. Studies: pubmed 29533715 (curl focus), 37015016 (calves), 33009197 (leg curl), 39699974 (leg extension).
// Threads, besides those above: r/bodybuilding/comments/3ff0hy, r/Fitness/comments/gajwfb and alw63j,
// r/naturalbodybuilding/comments/1gnhhln, 199b8qw and 1lcwo59 (seated leg curl), r/formcheck/comments/1srfxod, r/Fitness/comments/55qnfh and
// r/formcheck/comments/1r6l4t5 (cable crunch). Foot place on the Smith machine: exrx.net/Kinesiology/SmithSquat1.
// Where a line comes from is written here and in the notes below, not in the app, which keeps the guide pages short.
const g = (setup, cues, avoid, stop) => ({ setup, cues, avoid, stop });
const HAND = 'you feel sharp pain in your wrist or hand, or your grip is slipping';
module.exports = {
  'Incline bench press': g(['Set the bench to a low incline, about 30 to 45 degrees.', 'Lie back with head, shoulders and hips on the bench and feet flat.', 'Grip a little wider than your shoulders, thumbs around the bar.'],
    ['Pull your shoulder blades down and back, and keep them there.', 'Lower to your upper chest under control.', 'Keep wrists straight, with elbows under the bar.', 'Press up until your arms are straight.'],
    ['Bouncing the bar off your chest', 'Arching your lower back off the bench', 'Lifting heavy with no spotter or safety arms'], 'you feel sharp pain at the front of the shoulder'),
  'Shoulder press machine': g(['Set the seat so the handles start level with your shoulders.', 'Sit with your back against the pad and feet on the floor, keeping the natural curve in your lower back.'],
    ['Brace your stomach before you press.', 'Point your elbows slightly forward, not straight out to the sides.', 'Press up smoothly without shrugging.', 'Keep your wrists straight over your elbows.', 'Lower until the handles are back near shoulder height.'],
    ['Arching away from the pad', 'Dropping the weight quickly', 'Snapping your elbows straight'], 'you feel pinching or sharp pain in the shoulder'),
  'Seated chest press machine': g(['Set the seat so the handles line up with the middle of your chest.', 'Load both sides equally.', 'Sit with your back and head on the pad.'],
    ['Keep your shoulder blades back against the pad.', 'Press until your arms are nearly straight.', 'Keep elbows slightly below shoulder height.', 'Return slowly until you feel a light chest stretch.'],
    ['Letting your shoulders roll forward', 'Letting the weight slam down', 'Holding your wrists bent back'], 'you feel sharp pain at the front of the shoulder'),
  'Cable fly': g(['Set both pulleys at the same height and take one handle in each hand.', 'Step forward into a split stance so the cables are tight.'],
    ['Keep a slight bend in your elbows the whole time.', 'Bring your hands together by squeezing your chest.', 'Stand upright and keep your stomach braced.', 'Open slowly, and stop when your hands are level with your chest.'],
    ['Leaning forward to move the weight', 'Turning it into a press by bending your elbows', 'Letting the cables pull your arms behind you'], 'you feel sharp pain or pulling in the shoulder'),
  'Dumbbell lateral raise': g(['Stand tall with a dumbbell at each side.', 'Bend your elbows slightly.'],
    ['Lead with your elbows, not your hands.', 'Raise to about shoulder height.', 'Near the top, tilt the front of the dumbbells slightly up.', 'Keep your shoulders away from your ears.', 'Lower slowly, for about two seconds.'],
    ['Swinging your body to lift', 'Gripping too hard, so your forearms tire first', 'Lifting well above shoulder height'], 'you feel pinching at the top of the shoulder'),
  'Triceps pushdown': g(['Set the pulley above head height.', 'Stand tall and close, knees slightly bent, elbows tucked at your sides.'],
    ['Keep your elbows still. Only your forearms move.', 'Push down until your arms are straight.', 'Keep your wrists straight.', 'Let the handle rise slowly to about chest height.'],
    ['Leaning your body weight onto the bar', 'Letting your elbows drift forward', 'Bending your wrists at the bottom'], HAND),
  'Deadlift': g(['Stand with feet about hip to shoulder width, bar over the middle of your feet.', 'Push your hips back and bend down to grip the bar just outside your legs.', 'Lift your chest and flatten your back.'],
    ['Brace your stomach before the bar leaves the floor.', 'Push the floor away with your feet.', 'Keep the bar close to your legs.', 'Finish tall by pushing your hips forward.', 'Push your hips back first on the way down.'],
    ['Rounding your lower back', 'Jerking the bar off the floor', 'Leaning back at the top'], 'you feel back pain, or pain, tingling or numbness down a leg'),
  'Smith machine deadlift': g(['Set the bar and safety stops at about mid-shin or just below the knee.', 'Stand with the bar over the middle of your feet.', 'Grip just outside your legs and flatten your back.'],
    ['Brace your stomach, then unhook the bar.', 'Push through your whole foot.', 'Drive your hips forward to stand tall.', 'Send your hips back as you lower.'],
    ['Standing too far from the bar, as its path is fixed', 'Rounding your lower back', 'Forgetting the safety stops'], 'you feel back pain, or pain, tingling or numbness down a leg'),
  'Lat pulldown machine': g(['Set the thigh pad so it holds your legs down.', 'Grip the bar a little wider than your shoulders.', 'Sit tall and lean back slightly.'],
    ['Pull your shoulders down first, then bend your arms.', 'Drive your elbows down towards your sides.', 'Bring the bar to your upper chest.', 'Let it rise slowly until your arms are straight.'],
    ['Swinging backwards to pull', 'Pulling the bar behind your neck', 'Shrugging at the bottom'], 'you feel sharp pain in the shoulder or elbow'),
  'Cable pulldown': g(['Attach the handle to the top pulley.', 'Kneel or sit facing the cable, arms straight overhead.', 'Line your shoulders up over your hips and brace your stomach.'],
    ['Pull your shoulders down before your arms bend.', 'Pull your elbows to your ribs, not your hands to your chin.', 'Pause when the handle reaches your upper chest.', 'Return slowly to a full stretch.'],
    ['Crunching forward when you get tired', 'Leaning back to use your body weight', 'Letting the weight stack crash'], 'you feel sharp pain in the shoulder or elbow'),
  'Seated cable row': g(['Put your feet on the plate with your knees slightly bent.', 'Take the handle and sit up tall.'],
    ['Start by squeezing your shoulder blades back.', 'Pull the handle to your stomach.', 'Keep elbows close to your sides.', 'Reach forward slowly without rounding your lower back.'],
    ['Rocking back and forth', 'Shrugging your shoulders up', 'Locking your knees'], 'you feel pain in your lower back'),
  'Face pull': g(['Set the cable at about face height with a rope.', 'Step back until your arms are straight and the cable is tight.'],
    ['Start by squeezing your shoulder blades back.', 'Pull the rope towards your face, elbows high and out to the sides.', 'Pull the rope ends apart as you finish.', 'Pause, then return slowly.'],
    ['Using too much weight and leaning back', 'Shrugging your shoulders', 'Pushing your head forward'], 'you feel pinching in the shoulder'),
  'Dumbbell curl': g(['Stand tall with a dumbbell in each hand, palms forward.', 'Keep your elbows by your sides.'],
    ['Curl without moving your elbows forward.', 'Keep your wrists straight.', 'Squeeze briefly at the top.', 'Lower slowly until your arms are straight.'],
    ['Swinging your back', 'Curling your wrists towards you', 'Dropping the weight on the way down'], HAND),
  'Hammer curl': g(['Attach a rope to the bottom pulley.', 'Hold it with palms facing each other and stand tall.'],
    ['Keep your elbows at your sides.', 'Keep your thumbs up and wrists straight.', 'Curl until the rope is near your shoulders.', 'Lower slowly until your arms are straight.'],
    ['Arching your back to lift', 'Letting your elbows move forward', 'Shrugging your shoulders'], HAND),
  'Smith machine squat': g(['Set the bar at upper chest height, and the safety stops just below your lowest point.', 'Rest the bar across your upper back, not on your neck.', 'Stand about shoulder width, with your feet under the bar or slightly in front.'],
    ['Turn the bar off its hooks and brace your stomach.', 'Bend your hips back and your knees forward together.', 'Keep your back straight and your knees in line with your toes.', 'Go down until your thighs are about level with the floor.', 'Push up through your whole foot, and hook the bar back on after the last rep.'],
    ['Lifting your heels', 'Letting your knees fall inwards', 'Putting your feet far out in front'], 'you feel sharp knee pain or lower back pain'),
  'Leg press': g(['Sit with your back and hips flat on the pad.', 'Place your feet about hip to shoulder width on the plate.', 'Release the safety handles.'],
    ['Lower until your knees bend to about 90 degrees.', 'Keep your heels flat on the plate.', 'Keep your knees in line with your toes.', 'Push until your legs are nearly straight.', 'Put the safety handles back before you get off.'],
    ['Locking your knees at the top', 'Letting your hips lift off the pad', 'Pressing your thighs into your ribs'], 'you feel sharp knee pain or lower back pain'),
  'Calf raise on leg press': g(['Place the balls of your feet on the lower edge of the plate, heels free.', 'Push the plate up until your legs are nearly straight.', 'If the plate can still move with the safety stops on, leave them on.'],
    ['Push through the balls of your feet.', 'Rise as high as you can and pause.', 'Lower slowly until you feel a calf stretch.', 'Move only at your ankles.'],
    ['Bouncing at the bottom', 'Bending your knees to help', 'Carrying on when your feet start to slip'], 'you feel sharp pain in the calf or the tendon above your heel'),
  'Seated hamstring curl': g(['Set the backrest so your knees line up with the machine’s pivot.', 'Put the roller behind your lower legs, just above your ankles.', 'Lock the thigh pad down firmly, just above your knees.'],
    ['Keep your hips and back against the pads.', 'Pull your heels down and back under the seat.', 'Pause for a moment at the bottom.', 'Let your legs rise slowly until they’re nearly straight.'],
    ['Sliding forward or lifting your hips', 'Letting the weight pull your legs up fast', 'Kicking to start the rep'], 'you feel a cramp, a sudden pull, or pain behind the knee'),
  'Quad extension': g(['Sit back against the pad and line your knees up with the pivot.', 'Set the roller just above your ankles.', 'Hold the side handles.'],
    ['Straighten your legs smoothly.', 'Squeeze your thighs at the top for a moment.', 'Keep your hips down on the seat.', 'Lower slowly for about two seconds.'],
    ['Kicking the weight up', 'Leaning forward off the pad', 'Letting the weight stack slam'], 'you feel sharp pain around or under the kneecap'),
  'Cable crunch': g(['Fix the rope to the top pulley and kneel down facing it.', 'Sit your hips back towards your heels. They stay there for the whole set.', 'Hold the rope beside your head, with your hands near your forehead.'],
    ['Start with your chest up, so your stomach is stretched.', 'Curl your ribs down until your elbows come close to your thighs.', 'Keep your arms still. They only hold the rope.', 'Come up slowly, without letting the weight rest.'],
    ['Pulling the rope down with your arms', 'Rocking your hips up and down', 'Using a weight that lifts you off your heels'], 'you feel pain in your neck or lower back'),
  'Dumbbell Romanian deadlift': g(['Stand tall with the dumbbells in front of your thighs.', 'Set your feet about hip width and bend your knees slightly.'],
    ['Push your hips straight back.', 'Keep your back flat and the dumbbells close to your legs.', 'Stop when you feel a stretch behind your thighs, usually around mid-shin.', 'Drive your hips forward to stand.'],
    ['Rounding your back to reach lower', 'Turning it into a squat', 'Letting the dumbbells drift forward'], 'you feel back pain, or pain, tingling or numbness down a leg'),
  'Lateral raise machine': g(['Set the seat so your shoulders line up with the pivots.', 'Bend your elbows to about 90 degrees, with the pads just above them.'],
    ['Push out with your elbows, not your hands.', 'Raise to about shoulder height.', 'Keep your shoulders away from your ears.', 'Lower slowly and stay in control.'],
    ['Gripping the handles hard', 'Shrugging the weight up', 'Leaning to one side'], 'you feel pinching at the top of the shoulder'),
};

const more = (name, source, think, feel) => Object.assign(module.exports[name], { source, think, feel: (/^a /.test(feel) ? 'Feel ' : /^the /.test(feel) ? 'Feel it in ' : 'Feel it in your ') + feel + '.' });
const ACE = 'ACE Exercise Library';
more('Incline bench press', ACE, 'Push yourself away from the bar, down into the bench.', 'upper chest');
more('Shoulder press machine', ACE, 'Squeeze your glutes, then push the handles to the ceiling.', 'the front and sides of your shoulders');
more('Seated chest press machine', ACE + ' and NASM', 'Bring your upper arms together, not just your hands.', 'the middle of your chest');
more('Cable fly', ACE, 'Hug a wide tree.', 'chest, most of all as your hands meet');
more('Dumbbell lateral raise', ACE, 'Push the dumbbells out to the walls, not up.', 'the sides of your shoulders');
more('Triceps pushdown', ACE, 'Elbows pinned. Push the bar through the floor.', 'the back of your upper arms');
more('Deadlift', ACE, 'Push the floor away.', 'glutes and the back of your thighs');
more('Smith machine deadlift', 'ExRx.net', 'Leg press the floor, then bring your hips to the bar.', 'glutes and the back of your thighs');
more('Lat pulldown machine', ACE, 'Your hands are hooks. Put your elbows in your back pockets.', 'the sides of your back, below your armpits');
more('Cable pulldown', 'NSCA', 'Crush grapes in your armpits.', 'the sides of your back, below your armpits');
more('Seated cable row', ACE + ' and ExRx.net', 'Squeeze a pencil between your shoulder blades.', 'the middle of your back');
more('Face pull', 'NASM and NSCA', 'Finish like a double biceps pose.', 'the back of your shoulders');
more('Dumbbell curl', 'ExRx.net', 'Squeeze your upper arm, not the handle.', 'the front of your upper arms');
more('Hammer curl', ACE, 'Raise a mug to your shoulder: thumb up, wrist still.', 'the outside of your upper arms and top of your forearms');
more('Smith machine squat', 'ExRx.net', 'Spread the floor apart with your feet.', 'thighs and glutes');
more('Leg press', ACE, 'Push the plate away with your whole foot.', 'thighs and glutes');
more('Calf raise on leg press', 'NASM and ExRx.net', 'Push the plate away with your big toes.', 'calves, with a clear stretch at the bottom');
more('Seated hamstring curl', 'ExRx.net', 'Drag your heels back under the chair.', 'the back of your thighs');
more('Quad extension', 'ExRx.net', 'Lift in one second, then fight it all the way down.', 'the front of your thighs, just above your knees');
more('Cable crunch', 'ExRx.net', 'Bring your ribs to your belt buckle.', 'the front of your stomach, not your hips or neck');
more('Dumbbell Romanian deadlift', 'NASM', 'A rope pulls your hips back. Go back, not down.', 'a stretch behind your thighs, then your glutes');
for (const name of ['Seated chest press machine', 'Smith machine squat', 'Leg press', 'Calf raise on leg press']) module.exports[name].plates = true;
more('Lateral raise machine', ACE + ' and ExRx.net', 'Push the walls apart with your elbows.', 'the sides of your shoulders');

const tips = (name, ...list) => { module.exports[name].tips = list; };
tips('Incline bench press', 'Crack a walnut between your shoulder blades before you lift the bar out.', 'Grip the bar as hard as if you could bend it.');
tips('Shoulder press machine', 'Squeeze your glutes and tighten your stomach. It puts the work on your shoulders and spares your back.');
tips('Seated chest press machine');
tips('Cable fly', 'Your elbows only need to finish in front of your shoulders. Crossing your hands is optional.', 'If your elbows complain, do the same movement on a pec deck machine.');
tips('Dumbbell lateral raise', 'Lean forward a few degrees and let your arms drift slightly in front of you.');
tips('Triceps pushdown', 'Relax everything that isn’t doing the work, the way a guitar player keeps their hands loose.');
tips('Deadlift', 'Squeeze a lemon in each armpit before the bar moves.', 'At the top, drive your hips into the bar.');
tips('Smith machine deadlift', 'Squeeze a lemon in each armpit before you unhook the bar.');
tips('Lat pulldown machine', 'Picture snapping the bar in half as you pull.');
tips('Cable pulldown', 'Touch the muscle before you start. It’s easier to use one you can feel.');
tips('Seated cable row', 'Tuck your elbows into your pockets.');
tips('Face pull', 'Too heavy is the usual mistake. If you have to sway, go lighter.');
tips('Dumbbell curl', 'Think about squeezing the muscle, not moving the weight. In a 2018 study the group that did grew their upper arms more, 12% against 7%.');
tips('Hammer curl', 'This one is better for the forearms than the biceps. Keep palm-up curls for the biceps.');
tips('Smith machine squat', 'Feet about 5 cm further forward gives your glutes more to do and can spare a sore knee. More than that doesn’t help.', 'If your heels lift, your back is too upright. Sit back a little more.');
tips('Leg press', 'Feet higher works your glutes more, lower works your thighs more. The middle is a good default.');
tips('Calf raise on leg press', 'The stretched half matters most. In a 2023 study, reps done only there grew the inner calf more than full reps, so finish a tired set with short reps at the bottom.');
tips('Seated hamstring curl', 'You’re on the better machine. In a 2021 study, seated curls grew the hamstrings more than lying ones, 14% against 9%.', 'If you slide forward, tighten the thigh pad. Leaning your chest slightly over it holds you down and stretches the hamstrings more.');
tips('Quad extension', 'If the backrest tilts, lean back. In a 2024 study that grew the muscle down the middle of the thigh more, and the outer thigh about the same.');
tips('Cable crunch', 'Tense your stomach before you move, then bring your elbows to your knees, not to the floor.');
tips('Dumbbell Romanian deadlift', 'Aim your hips at the top corner of the room behind you.');
tips('Lateral raise machine', 'These are tiny muscles. Lower the weight, then probably lower it again.');

// Out on the hard part, in on the way back, as the ACE and ExRx steps describe. Heavy hinges and squats brace first.
const breathe = (text, ...names) => { for (const name of names) module.exports[name].breathe = text; };
breathe('In as you lower, out as you press.', 'Incline bench press', 'Shoulder press machine', 'Seated chest press machine');
breathe('In as you open, out as your hands come together.', 'Cable fly');
breathe('Out as you raise, in as you lower.', 'Dumbbell lateral raise', 'Lateral raise machine', 'Dumbbell curl', 'Hammer curl', 'Calf raise on leg press');
breathe('Out as you push down, in on the way up.', 'Triceps pushdown');
breathe('Breathe in and brace before each rep. Out once you’re past the hardest part.', 'Deadlift', 'Smith machine deadlift', 'Smith machine squat', 'Dumbbell Romanian deadlift');
breathe('Out as you pull, in as the weight goes back.', 'Lat pulldown machine', 'Cable pulldown', 'Seated cable row', 'Face pull');
breathe('In as you lower, out as you push. Don’t hold your breath through the set.', 'Leg press');
breathe('Out as you curl, in as you return.', 'Seated hamstring curl');
breathe('Out as you straighten your legs, in as you lower.', 'Quad extension');
breathe('Breathe out fully as you curl down, in as you come back.', 'Cable crunch');

// For when a lift is felt in the wrong muscle. Only where a source answers it: threads r/Fitness/comments/arawj5 (pulldown), 93uneh (row),
// 31asg5 (crunch) and 3d1s3a (curl), r/bodybuilding/comments/3dhozx (lateral raise), r/workouts/comments/1h64ddo (leg curl),
// r/formcheck/comments/1greker (Romanian deadlift) and 1ru9qq7 (face pull), r/beginnerfitness/comments/1swquyc and
// r/naturalbodybuilding/comments/14pcx9s (chest press); everydayhealth.com/workouts-activities/leg-press-mistakes.
const elsewhere = (where, fix, ...names) => { for (const name of names) module.exports[name].elsewhere = { where, fix }; };
elsewhere("In your forearms or biceps", "Lay your thumbs beside your fingers instead of around the bar, so your hands are only hooks. Drop to about 60% of the weight until you can feel your back doing it.", "Lat pulldown machine", "Cable pulldown");
elsewhere("In your arms", "Don’t wrap your thumbs around the handle, and pull your elbows back and down. Go lighter until you feel your back.", "Seated cable row");
elsewhere("Between your shoulder blades", "Go much lighter, and lead with your hands. They should finish further back than your elbows.", "Face pull");
elsewhere("In your forearms", "Loosen your grip, and don’t let your wrists curl.", "Dumbbell curl");
elsewhere("In your neck", "Stop at shoulder height. Push your shoulders down while your hands go up, one arm at a time if that’s easier.", "Dumbbell lateral raise", "Lateral raise machine");
elsewhere("In your shoulders or triceps", "Pull your shoulder blades back and lift your chest before each rep. Go lighter and lower slowly. Some of it is normal, because both help.", "Seated chest press machine", "Incline bench press");
elsewhere("In your calves", "Move the pad up from your heels to your lower calves, and keep your feet relaxed.", "Seated hamstring curl");
elsewhere("In your lower back", "Bend your knees only slightly and send your hips further back. Stop going down when your hips stop moving.", "Dumbbell Romanian deadlift");
elsewhere("In your lower back", "You’re probably going too deep. Stop before your hips lift off the pad, or put your feet a little lower.", "Leg press");
elsewhere("At the front of your hips", "You’re folding at the hips. Keep them still, use less weight and bring your breastbone to your belly button.", "Cable crunch");
