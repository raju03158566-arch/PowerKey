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

  @override
  void initState() {
    super.initState();
    channel.invokeMethod<String>('getText').then((v) => text.text = v ?? '');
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

  @override
  Widget build(BuildContext context) {
    return Scaffold(
      appBar: AppBar(title: const Text('PowerKey')),
      body: ListView(padding: const EdgeInsets.all(20), children: [
        const Text('Press both volume buttons to lock. Hold them for 1 second for the power menu.'),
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
        FilledButton(
          onPressed: () async {
            final ok = await channel.invokeMethod<bool>('start') ?? false;
            say(ok ? 'Voice starting. Check the notification.' : 'Allow the microphone in app settings, then try again.');
          },
          child: const Text('Start listening'),
        ),
        TextButton(onPressed: () => channel.invokeMethod('stop'), child: const Text('Stop listening')),
      ]),
    );
  }
}
