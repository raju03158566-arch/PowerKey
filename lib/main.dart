import 'package:flutter/material.dart';
import 'package:flutter/services.dart';

void main() => runApp(MaterialApp(
      title: 'PowerKey',
      theme: ThemeData(colorSchemeSeed: const Color(0xFF1F5C4A)),
      darkTheme: ThemeData(colorSchemeSeed: const Color(0xFF1F5C4A), brightness: Brightness.dark),
      home: const Home(),
    ));

class Home extends StatefulWidget {
  const Home({super.key});
  @override
  State<Home> createState() => _HomeState();
}

class _HomeState extends State<Home> {
  static const channel = MethodChannel('powerkey');
  final text = TextEditingController();
  bool voice = false;

  @override
  void initState() {
    super.initState();
    channel.invokeMethod<String>('getText').then((v) => text.text = v ?? '');
    channel.invokeMethod<bool>('getVoice').then((on) {
      if (on == true) setVoice(true);
    });
  }

  @override
  void dispose() {
    text.dispose();
    super.dispose();
  }

  void say(String message) {
    if (!mounted) return;
    ScaffoldMessenger.of(context).showSnackBar(SnackBar(content: Text(message)));
  }

  Future<void> setVoice(bool on) async {
    var result = false;
    if (on) {
      result = await channel.invokeMethod<bool>('start') ?? false;
      if (!result) say('Allow the microphone in app settings, then try again.');
    } else {
      await channel.invokeMethod('stop');
    }
    if (mounted) setState(() => voice = result);
  }

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('PowerKey')),
      body: ListView(padding: const EdgeInsets.all(20), children: [
        const Text('Press both volume buttons to turn the screen off or on. With the screen on, hold them for 1 second for the power menu.'),
        const SizedBox(height: 12),
        FilledButton(
          onPressed: () => channel.invokeMethod('access'),
          child: const Text('Turn on button control'),
        ),
        const SizedBox(height: 32),
        TextField(
          controller: text,
          maxLines: 3,
          decoration: const InputDecoration(labelText: 'Text to show on "screen on"', border: OutlineInputBorder()),
        ),
        const SizedBox(height: 12),
        OutlinedButton(
          onPressed: () async {
            await channel.invokeMethod('save', text.text);
            say('Text saved');
          },
          child: const Text('Save text'),
        ),
        const SizedBox(height: 32),
        SwitchListTile(
          contentPadding: EdgeInsets.zero,
          title: const Text('Voice command'),
          subtitle: const Text('Say "screen on" to show your text'),
          value: voice,
          onChanged: setVoice,
        ),
      ]),
    );
  }
}
