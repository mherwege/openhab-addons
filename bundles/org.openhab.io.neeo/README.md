# openHAB NEEO Integration

This integration will allow openHAB things/items to be exposed to the NEEO Brain and allow the NEEO smart remote to control them.
NEEO is a smart home solution that includes an IP-based remote.
More information can be found at [NEEO](https://neeo.com) or in the forums at [NEEO Planet](https://planet.neeo.com).
**This integration was not developed by NEEO** - so please don't ask questions on the NEEO forums.

The openHAB NEEO integration allows mapping of openHAB Things/Items to a NEEO device/capabilities (see Mappings below).
Additionally, this integration provides full two-way communication between an openHAB instance and a NEEO Brain.

This integration complements the NEEO binding by exposing a brain's devices to all other brains as well (allowing you to create multi-brain recipes).

## Features

The openHAB NEEO Integration will provide the following:

- Automatic discovery of NEEO brains on the network and automatic registering of the openHAB as an SDK.
- A NEEO dashboard tile that will show the status of NEEO Brain connections and provide the ability to customize the mapping between openHAB equipment/things/items and NEEO device/capabilities.
- Discovery of openHAB devices on the NEEO app.
- Full two-way communication between openHAB and brain.

Item changes in openHAB will appear in NEEO and vice versa.

## Troubleshooting

If searching for openHAB devices on the NEEO Brain is always returning nothing, here are a few tips to solve the issue:

1. Read sections IP Address and openHAB Primary Address below.
1. Make sure the openHAB primary address is set to an address that is reachable from the NEEO Brain (see openHAB Primary Address section below).
1. Make sure your firewall is not blocking access to the openHAB server.
1. Your search criteria has included too many openHAB devices (especially if "Expose All Equipment" or "Expose All Things" setting has been turned on).

The NEEO brain has an (unknown) size limit to the amount of items that can be returned for a search and you may be going beyond that limit.
Narrow your search to a specific item to see if you were hitting that search limit.

### IP Address

Whatever openHAB (with this integration) runs on will need a static IP address assigned to it.
The integration will register the IP address with the brain and the brain will callback to the IP address.
If your IP address changes, the brain will no longer be able to reach the integration and operation will fail (such as a search or receiving any updates in NEEO).

### openHAB Primary Address

This integration will use the primary address defined in openHAB to register itself as an SDK with the NEEO Brain (allowing the NEEO Brain to discover your devices and to callback to openHAB to retrieve item values).
If you change the primary address option, this binding will de-register the old address and re-register the new address with the NEEO Brain.

## Mappings

For openHAB equipment/things/items to appear on the NEEO system, you must create mappings between openHAB and NEEO.
To accomplish this, go to the NEEO Integration dashboard (typically <http://localhost:8080/neeo/index.html>).
This will open up a screen similar to the following:

![Configuration](doc/dashboardmain.png)

### Tabs

There are a number of tabs:

1. Brains - will allow you to view the status of any connected brain (see Brains Tab below).
1. Devices - will allow you to configure the devices for the brain (see Devices Tab below).

The dashboard uses the light or dark mode that is selected in the main UI of openHAB, if you open both in the same browser.

Press the refresh button (next to the tab header) to refresh the information on the particular tab.

### Brains Tab

The Brains tab provides a listing of all NEEO brains that have been found, some information about them and their current status (connected or not).

If your brain has not been discovered, press the "Add Brain" button.
Sign in with your openHAB administrator account when prompted and enter the Brain's IP address.
The brain should be listed in the resulting table.

#### Actions

1. The 'phone' icon will bring up the EUI associated with the NEEO Brain.
1. The 'file' icon will allow you to view the associated NEEO Brain's log.
   Use the Copy button to copy the log to the clipboard.
1. The 'dot' icon will blink the LED on the associated NEEO Brain (allowing you to identify the brain if you have multiple ones).
1. The 'trash' icon will disconnect from the related Brain.

This will allow you to remove a stale (no longer used) Brain or remove the Brain to be rediscovered again (which may fix a communication issue with the brain).

Please note the integration will properly handle IP address changes.
If the brain is assigned a new IP address, the integration will reconnect to the new IP address change when it receives the notification.
You can force the issue immediately by doing an "Add Brain" with the new IP address.

### Devices Tab

The Devices tab is where you specify the mappings.

There are three types of devices listed here:

1. openHAB equipment - any equipment in the semantic model of openHAB, with its points.
1. openHAB things - any openHAB 2 Thing in the openHAB system and optionally (see configuration), any NEEO binding Thing.
1. custom devices - these are devices you defined that can mix/match any openHAB 1 or openHAB 2 item.

openHAB equipment is the best fit in most cases: it already groups the items you control together, also when they come from different things.
See openHAB Equipment below for the details.

openHAB things can be mapped to a NEEO device and the items within the thing can be mapped to NEEO device capabilities (buttons, lists, switches, sliders, etc.).
Custom devices don't exist in openHAB as equipment or thing, but you would like to define them as a NEEO device.
You can then add openHAB 1/openHAB 2 items to that custom device and those items will be mapped to NEEO device capabilities.

There are two types of items supported:

1. Any valid openHAB item (openHAB 1 or openHAB 2).
1. Trigger channels - any trigger channel defined in an openHAB thing or any trigger channel that you add to a device (regardless of whether it is an openHAB equipment, an openHAB thing or a custom device).

Trigger channels are useful to add to a device if you want to add a button on NEEO that when pushed, can perform some rule that you have defined on a trigger.

Please review [NEEO SDK](https://github.com/NEEOInc/neeo-sdk) documentation before attempting to map.
This document describes some (but not all) of the requirements for NEEO things and capabilities.
The NEEO SDK document is written from the perspective of writing native plugins for NEEO but much of its concepts apply here.

Mappings consist of two parts:

1. Mapping of an openHAB equipment or thing to a NEEO device or the creation of a new custom device.
1. Mapping of an openHAB item or trigger channels to one or more NEEO capabilities.

Please see this screenshot for reference to the next two sections.
This screen shows the mapping of a radio, with its buttons, a text label, a slider and a list:
![Configuration](doc/dashboardthings.png)

#### openHAB Equipment

Every item with an equipment tag in the semantic model is listed, if it has at least one point.

- The points of equipment that is part of the equipment are included, with the label of that equipment in front. For example, a TV set also has the points of the receiver in it.
- An equipment that is a single item instead of a group has that item as its only point.
- All equipment is excluded by default, unless you use the option `exposeAllEquipment` (see Configuration).
- The name of the device is the label of the equipment. A new label, and added or removed points, are picked up automatically. New points are excluded until you map them, unless you use the option `exposeAllEquipment`. The NEEO labels of the points you already saved don't change.
- The name of the item identifies the device. If you rename the item, you need to set up the device again and add it again on the Brain.
- Points have no trigger channels, but you can add your own trigger to the device.

Press the magic wand icon to fill in the types that follow from the semantic tags and the item types.
It only changes what is still excluded, and nothing is saved until you press the SAVE icon.
Types that need more information, such as buttons and lists, are not filled in.

The items of an equipment are normally also linked to a thing.
Expose only one of them, or you get the same device twice on the Brain.
The dashboard shows a warning sign next to the name when items are exposed by more than one equipment or thing.

#### NEEO Text Label

The NEEO text label type will allow you to specify showing the label and text or just the text.
To show both a label and the text on the NEEO remote, uncheck the check mark next to the associated label field and enter the label you wish to assign to the text.
By turning off the label and specifying the format of the text field, you will be able to create your own custom label then.

##### NEEO List

You can now specify a LIST type for items.
A list is simply a list of labels and associated values that the user can choose from on the remote (similar, in concept, to a dropdown).
Simply choose the LIST type and press the icon that appears next to the label.
Choose where the entries of the list come from:

- The table: entries you define yourself, see below.
- The options of the item: the command options of the item, or its state options if it has no command options.
  Selecting an entry sends its value to the item, you can choose what the remote does next.
  The list follows the options, so it suits channels with dynamic options such as the TV channels of a set-top box.
- A transformation: a script that provides the entries, see [Lists from a Script](#lists-from-a-script).

For the table, specify for each entry:

1. The value to send to openHAB if the item is chosen.
1. The label shown on the remote for that value.
1. What the remote does after the choice: close the list, go to the first level, go back a level, reload the list or stay in it.
1. An optional URI to an image to show for the line.
1. An optional other item to send the value to, instead of the item of the list.

The image will be scaled down by the remote.
Best practice: although you can specify any URI, to avoid issues where the internet is not available (or the source of the image is offline) - put the image in your conf/images directory and specify the URI to that.
That way the image will always be available if openHAB is running.

Please note that any changes to the LIST will become active IMMEDIATELY upon saving changes.
There is no need to drop and re-add the device if you make changes (even though the UI may say to re-add the device).

##### Browsing with the Options of an Item

Some bindings let you browse a library through the options of an item: selecting an option replaces the options with the next level.
Examples are the `browse` channels of the UPnP Control and Volumio bindings.
Choose `Reload` as the action after selecting an option to browse in a single list on the remote.
The integration then waits for the new options, for 10 seconds at most, before the remote reloads the list.

Entries in the table are shown before the options.
Use these to do something with the selection, such as an entry that sends `PLAY` to another item.
The options have no images or second line, use a script if you need these.

##### Lists from a Script

With a transformation as the source, a list can have several levels, images and actions, for instance to browse a music library.
Enter the transformation as `JS(browse.js)`, `JS(browse.js?argument=value)` or `JS(config:js:browse?argument=value)`.
Any transformation service will do, but a scripting language is the obvious choice.
A list still needs an item: use a String item that isn't read-only, the item itself is not changed.

The transformation is called with a JSON request:

| Request                      | Expected result                                       |
|------------------------------|-------------------------------------------------------|
| `{}`                         | The entries of the first level                        |
| `{"browse": "<identifier>"}` | The entries of the level that belongs to `identifier` |
| `{"action": "<identifier>"}` | None, the script has to execute the action            |

The result is a JSON object with an optional `title` and the `items`:

| Property   | Description                                                                                         |
|------------|-----------------------------------------------------------------------------------------------------|
| `title`    | First line of the entry                                                                             |
| `label`    | Second line of the entry                                                                            |
| `image`    | Full URL of the image                                                                               |
| `browse`   | Identifier of the level to open when the entry is selected                                          |
| `action`   | Identifier of the action to execute when the entry is selected                                      |
| `uiAction` | What the remote does after the action: `close`, `goToRoot`, `goBack`, `reload` or nothing if absent |
| `tile`     | `true` to only show the image, over the full width                                                  |

The identifiers are strings of your choice, they come back unchanged in the next request.
Always return the complete list, it is split in pages for the remote.
If the transformation fails, a warning is logged and the remote shows no list.

You can use the code icon ("Script template") next to the transformation to get a script to start from.
It needs the JavaScript Scripting add-on, and can be used in two ways:

- Transformation in the UI: copy the code and paste it in a new transformation of type `js` in the settings of the UI.
  Enter the transformation as `JS(config:js:<ID>)`, with the ID you gave it.
- Script file: download the file and put it in the `transform` folder of your openHAB configuration.
  If you didn't enter a transformation yet, it is filled in for you.

Add your own entries and actions.
The same script is used for all requests, so declare everything inside the function, like in this example:

```javascript
(function (input) {
  const { items } = require('openhab');

  const request = JSON.parse(input);
  if (request.action) {
    items.getItem('Scene').sendCommand(request.action);
    return '';
  }
  if (request.browse === 'evening') {
    return JSON.stringify({ title: 'Evening', items: [
      { title: 'Dinner', action: 'DINNER', uiAction: 'close' },
      { title: 'Movie', label: 'Lights off', action: 'MOVIE', uiAction: 'close' }
    ] });
  }
  return JSON.stringify({ title: 'Scenes', items: [
    { title: 'Evening', browse: 'evening' },
    { title: 'All off', action: 'OFF', uiAction: 'close' }
  ] });
})(input);
```

#### Equipment or Thing to Device

The first step in mapping is to map an openHAB equipment or thing to a NEEO device type.
You may either choose an existing openHAB equipment or thing, or create a new custom device by pressing the "+ Custom" button and assigning a name to it.

The following action can then be performed:

1. Press the "+" (or "-") icon to see/hide the items for the device.
1. Press the "i" button to see information about the device (online status, UID on the Brain, driver version, etc).
1. [Custom devices] Modify the device name.
1. Specify or choose the NEEO device type for the device.
1. [openHAB equipment] Press the magic wand icon to use the suggested types for everything that is excluded.
1. [Custom devices] Press the "+" icon to add new items to the device.
1. Press the puzzle piece icon to add new trigger channel to the device.
1. Press the SAVE icon to save the mapping for the device.
1. Press the REFRESH icon to refresh the mapping to the last saved state (discarding any pending changes).
1. [openHAB equipment and things] Press the RESTORE icon to restore the mapping to its original content (discarding any pending changes).
1. [Custom devices] Press the DELETE icon to delete the device.
1. [devices with trigger channel(s)] Press the code icon ("Rules template") to get example rules for the triggers.
1. [NON-ACCESSORIE/LIGHT] Specify device timings (see below).

The list of device types is unknown, must match those that NEEO expects (such as "ACCESSORIE", "AUDIO", etc.), and you have the ability to enter the device type directly or select from a list of device types that have been discovered (although all may not be functional on the NEEO brain yet).
Please review the NEEO SDK documentation for hints on what device types are supported and what capabilities are supported by each device type.

Please note that "ACCESSORIE" is not a misspelling.
That is how the NEEO brain expects it.
You may specify a type of "ACCESSORY" when defining a new type, but after saving, the type will switch back to "ACCESSORIE".

#### Properties Page

The properties page (accessible via the gear icon) will present properties specific to the device.

##### Advanced Properties

1. The driver version can be used to override the driver version sent to the brain. Please note that this number is automatically incremented by one whenever you save the device definition.
1. The 'Specific name' can be used to override the device name presented to the NEEO Brain.
1. The 'Custom Icon' can be used to assign a custom icon to the device (if left blank, the icon is assigned by the NEEO Brain according to the NEEO Type).

The only 'officially' supported custom icon is "sonos"; however, you can assign any variety of icons available on the brain.
A list of some of the icons that can be assigned: ![Configuration](doc/icons.png)

##### Device Timings

You can specify three device timings for any non ACCESSORIE and non LIGHT device:

1. ON - specify how long (in milliseconds) it take the device to turn on.
1. SWITCH - specify how long (in milliseconds) it takes the device to switch inputs.
1. OFF - specify how long (in milliseconds) it takes the device to turn off.

If the device does not have power state or doesn't support input switching, the numbers will be ignored.

##### Device Capabilities

The following device capabilities are available:

1. "Always On" - check if there is no power management for the device.

You do NOT need to specify any POWER buttons or POWER STATE sensor nor will the device be marked as 'stupid'.

##### UID on the Brain

The Brain identifies a device by a UID of at most 48 characters, made from the UID of the thing, or from the item name of the equipment.
It cuts off longer UIDs, the "i" button shows the UID as it is on the Brain.
This is not the name you see when you search for a device on the Brain, that is the name of the device in the dashboard (the label of the equipment or thing).
When you save a device that would get the same UID as another device, it automatically gets its own UID on the Brain, and the dashboard tells you so.
If that device was already on the Brain, you need to delete it there and add it again.

#### Example

In the example screen shown above:

1. The Russound AM/FM tuner was mapped to an "ACCESSORIE" NEEO type.
1. The Russound Great Room zone was mapped to an "AUDIO" device (to allow volume keys to work).

Any device type that is marked with any type will be visible to the NEEO App when searching for devices.

### Format

When you have a text label, you can specify the text format to use and will be prefilled if the channel provides a default.
You can use any standard Java string format for the value.
You may also provide a transformation format (in the same format as in an .items file).
Example: "MAP(stuff.map):%s" will use the MAP transformation file "stuff.map" to convert the value to a string.

#### Items to Capabilities

The second step is to map openHAB items to one or more NEEO capabilities.
A NEEO capability can either be a virtual item on the screen or a hard button on the remote.

For each item, you may:

1. Press the ADD icon to add a new mapping from the openHAB item (or DELETE icon to delete the mapping).
1. Specify or choose the NEEO capability type for the openHAB item.
1. Specify the NEEO label (or hard button) for the mapping.
1. Optionally set the format or command for the mapping.

At the time of this writing, the following NEEO capability types are supported:

1. Text Label - this will simply take the toString() of the item value and optionally format via the Java String Format found in the "Format/Command" field before sending it to the NEEO brain.
1. Button - this will create a virtual button with the text from the "NEEO Label".
Upon pressing the button, the specified command in the "Format/Command" will be sent to the item (or ON will be sent if nothing has been specified).
The command `TOGGLE` switches between ON and OFF, or between PLAY and PAUSE for a player.
Please note that you can also specify a hard button in the "NEEO Label"; in which case, nothing will appear on the NEEO remote screen and the action will occur from the NEEO remote hard button.
You must specify all the hard buttons for a capability (as specified in the NEEO SDK documentation) for the button to work.
Example: if you only defined VOLUME DOWN but not VOLUME UP, the button will not work on the remote.
Likewise, which hard buttons are active or not additionally depends on the NEEO device type.
1. Switch - this will create a virtual switch with the text from the "NEEO Label" and will send an ON or OFF command to the associated item.
For a rollershutter item, ON sends DOWN (closed) and OFF sends UP (open).
Additionally, a switch can be bound to hard button pairs (the VOLUME keys, the POWER ON/OFF, the CHANNELS, etc).
The command that is sent is dependent on the KEYS chosen (POWER ON/OFF will send ON/OFF to the underlying item; all others will send an INCREASE/DECREASE).
Similar to the "Button" type, please review the NEEO SDK documentation.
1. Slider - this will create a virtual slider that will send the associated value to the item.
The value sent will always be between 0 and 100.
1. ImageURL - this will create an image on the remote from the toString() of the item value (assuming it is a URL to an image).
The size is `small` (as high as a button) or `large` (the full width, the default).
1. Sensor - this will create a sensor (non-visual) that can be used in recipes on the brain.
1. Power - this will create a power state sensor on the brain that can be used to stop/start the device.
NOTE: you MUST also assign a POWER OFF/POWER ON for this to work.
1. List - this will create a directory on the brain that can be used to show a list.

The label assigned will show up on the remote to start the list processing.
When a user selects a list item on the remote, the command that will be sent will be the value associated with the list item selected.

Please note the value for each of the hard buttons is specified in the NEEO SDK documentation.

#### Hard Buttons

A button only reacts to a hard key on the remote when its NEEO label exactly matches a name the brain maps to that key.
The "NEEO Label" dropdown offers these names under "Hard Buttons" (taken from the brain's key mappings on firmware 0.53.x):

| Group      | NEEO labels                                                                       |
|------------|-----------------------------------------------------------------------------------|
| Volume     | MUTE TOGGLE, VOLUME UP, VOLUME DOWN                                               |
| Channel    | CHANNEL UP, CHANNEL DOWN                                                          |
| Cursor     | CURSOR UP, CURSOR DOWN, CURSOR LEFT, CURSOR RIGHT, CURSOR ENTER (the OK key)      |
| Navigation | BACK, EXIT, MENU, GUIDE, MENU HOME, MENU DISC                                     |
| Transport  | PLAY PAUSE, NEXT, PREVIOUS, FORWARD, REVERSE, NEXT TRACK, PREVIOUS TRACK          |
| Tuner      | PRESET UP, PRESET DOWN, TUNING UP, TUNING DOWN                                    |

Some keys send a different name on a long press:

- MENU key: a short press sends GUIDE, a long press sends MENU.
- BACK key: a short press sends BACK, a long press sends EXIT (TV and DVB devices).

Define both names if the device should react to both presses.
Which names a key sends also depends on the NEEO device type.

Labels like ENTER, HOME, SKIP FORWARD or SKIP BACKWARD are not mapped to any hard key; use CURSOR ENTER, MENU HOME, NEXT and PREVIOUS instead.

#### Control Buttons

The "Control Buttons" in the dropdown are other names the brain recognizes.
The brain uses them to build the screens of a device, so a group of buttons only shows when all its labels are mapped, unless noted as optional:

| Screen buttons   | NEEO labels                                                                                                  |
|------------------|--------------------------------------------------------------------------------------------------------------|
| Power            | POWER ON, POWER OFF (used for the power steps in recipes)                                                    |
| Number pad       | DIGIT 0 to DIGIT 9, optionally INFO and GUIDE                                                                |
| Color buttons    | FUNCTION RED, FUNCTION GREEN, FUNCTION YELLOW, FUNCTION BLUE                                                 |
| Transport        | PLAY and PAUSE, optionally STOP; or PLAY PAUSE TOGGLE and STOP                                               |
| Transport search | REVERSE, FORWARD                                                                                             |
| Transport scan   | PREVIOUS, NEXT                                                                                               |
| Transport skip   | SKIP SECONDS BACKWARD, SKIP SECONDS FORWARD                                                                  |
| Record           | RECORD, MY RECORDINGS, LIVE (each optional)                                                                  |
| Language         | SUBTITLE, LANGUAGE (each optional)                                                                           |
| Disc             | EJECT or OPEN/CLOSE                                                                                          |
| Streaming apps   | AMAZON, CRACKLE, GOOGLE PLAY, HULU, HULU PLUS, NETFLIX, INPUT SPOTIFY, VIMEO, VUDU, YOU TUBE (each optional) |
| Climate          | TEMP UP, TEMP DOWN                                                                                           |
| Climate fan      | FAN SPEED UP, FAN SPEED DOWN                                                                                 |
| Climate mode     | MODE, POLLEN MODE, TOBACCO MODE (each optional)                                                              |
| Climate control  | FAN SPEED, ION, OSCILLATION, TIME (each optional)                                                            |
| Sky              | BOX OFFICE, SKY, SERVICES, GUIDE, INTERACTIVE (each optional, only for Sky receivers)                        |
| Inputs           | INPUT followed by the input name, like INPUT HDMI 1 (not in the dropdown, type the label)                    |

SHUFFLE TOGGLE, REPEAT TOGGLE and CLEAR QUEUE are names used by the NEEO player.
They can be mapped as buttons, but don't create the player screen on their own.

Which groups are shown also depends on the NEEO device type.
See the [NEEO widget documentation](https://github.com/NEEOInc/neeo-sdk/blob/master/widgetDocumentation.md) for the details.

The following chart shows what openHAB command types are supported for each NEEO Capability type:

| NEEO Capability Type | openHAB Command Type                                                                                                              |
|----------------------|-----------------------------------------------------------------------------------------------------------------------------------|
| Text Label           | Any                                                                                                                               |
| Button               | Any non-readonly item                                                                                                             |
| Switch               | OnOffType, IncreaseDecreaseType, NextPreviousType, OpenClosedType, PlayPauseType, RewindFastforwardType, StopMoveType, UpDownType |
| Slider               | PercentType, DecimalType, HSBType, QuantityType                                                                                   |
| ImageURL             | StringType                                                                                                                        |
| Power                | OnOffType                                                                                                                         |
| List                 | StringType, DecimalType, QuantityType                                                                                             |

##### HSBType

HSBType has three attributes: Hue, Brightness, and Saturation.
This type is special in that the integration will create four capabilities for it:

1. The first capability will allow you to control the on/off and will be named simply "item".
1. The second capability will allow you to control the HUE and will be named "item (Hue)".
1. The third capability will allow you to control the brightness and will be named "item (Bri)".
1. The fourth capability will allow you to control the saturation and will be named "item (Sat)".

If you are trying to bind a LIFX or HUE bulb, here are the following channels you need to create to enable the NEEO Light capability:

1. Set the device type to "LIGHT".
1. Set the overall (HSBType) item to a NEEO type of "Power".
1. Duplicate the overall item and on the duplicate, set the NEEO Type to "Switch" with the label "POWERONOFF".
1. Duplicate the overall item (again) and on the duplicate, set the NEEO Type to "Switch" with a label of "power".
1. Set the HUE/SATURATION/TEMPERATURE to a NEEO type of "Slider" (you can set the BRIGHTNESS as well - but NEEO will automatically assign that for you).

Please note that NEEO will automatically combine all your "LIGHT" types into a single light on the remote (not ideal).
You will get a single screen with all lights listed, with a power toggle and slider for brightness.
You will need to add the HUE/SATURATION/TEMPERATURE as shortcuts.

##### Power State Capability Type

The power state capability type _REQUIRES_ a POWER ON and POWER OFF button to be assigned as well.
This is a NEEO Brain requirement for the power state.
Sending ON to the power state item will start the device (similar to POWER ON button) and will stop the device on OFF.

##### Custom Device Items

When you press the "+" icon (on the device) to add new items to the custom device, you will be presented with a screen that will allow you to:

1. Add a new item by pressing the "Add Item" button.
1. Delete all your items by pressing the "Delete All" button.
1. Import openHAB 1 items from .item files by pressing the "Import Item" button.

The items section then provides a list of the items you have specified.
To specify a new item, simply click on the line in question and then enter the item name.
All item names (openHAB 1 and openHAB 2) are shown in the dropdown (and will allow you to search/choose from that dropdown).
You will NOT be able to select an item not shown in this list - all items must be valid openHAB items.

You can delete individual items by pressing the "-" key next to it.

Pressing OK will add those items to the custom device.
Pressing Cancel will simply dismiss the window without performing any action.

#### Trigger Channels

Pressing the puzzle piece icon will add a new trigger channel to the associated device.
A trigger channel will appear as a button on the NEEO Brain (with the specified label) and when pressed, will create a trigger event (with the optional payload) to be consumed by a rule.
You can use the code icon ("Rules template") on the device to get example rules in JavaScript for its trigger channels.
The icon is only shown for devices with trigger channels, and can only be used when all changes are saved.
The rules need the JavaScript Scripting add-on, and are available in two forms:

- Rule in the UI: a single rule for all trigger channels.
  Copy the code, create a new rule in the UI and paste it in the Code tab with YAML selected.
- Script file: a rule for each trigger channel.
  Download the file and put it in the `automation/js` folder of your openHAB configuration.

Add your own actions to the rules.
The payload of the trigger is available as `event.receivedEvent`:

```javascript
const { rules, triggers } = require('openhab');

rules.JSRule({
  name: 'TV MyTrigger',
  triggers: [triggers.ChannelEventTrigger('mqtt:topic:tv:MyTrigger')],
  execute: (event) => {
    const payload = event.receivedEvent;
    // do something here with the payload
  }
});
```

##### Example

In the example screen above:

1. The "KeyRelease Event" item was duplicated 3 times and bound to the hard buttons "CURSOR LEFT", "CURSOR RIGHT", "CURSOR UP" and "CURSOR DOWN".
Furthermore the command string "MenuLeft" will be sent to the "KeyRelease Event" item when the "CURSOR LEFT" hard button is pressed on the remote (right/up/down for the other buttons).
1. The "Source" item was duplicated once and will create two virtual buttons on the NEEO screen labeled "AM/FM" and "PANDORA".
Pressing the "AM/FM" button the remote screen will send the value 1 to the "Source" item (2 if pressing the "PANDORA" button).
1. The "Status" item was bound to both the power state and a switch assigned to the POWER ON/OFF hard buttons.
Pressing the POWER ON/OFF will send ON/OFF to the "Status" item.
1. The "Volume" item was duplicated once.

The first instance is assigned to a text label that will then be formatted with the "VOLUME % of %%".
The second instance binds the item to a switch that uses the hard volume buttons on the remote.
When the volumes keys are pressed, a "INCREASE" or "DECREASE" will be sent to the item.

### Integration Storage

All data used by the integration is stored under the "userdata/neeo" directory (please note that this directory is shared with the NEEO binding).
You may backup and restore these files as needed.
If you restore the directory, you will likely need to restart openHAB for the new file contents to be applied.

There are three files being stored by the integration.

The file `discoveredbrains.json` contains the brains that are discovered or manually added from the 'brains' tab.
As brains are discovered, manually added, or removed, this file will be updated.

The file `neeodefinitions.json` contains the device mappings defined on the Devices tab.
As definitions are saved, this file will be updated.
The mapping of a thing or equipment that no longer exists is kept, so it is used again when the thing or equipment comes back.
If a mapping can't be read, it is ignored, and a copy of the original file is made with the extension `.invalid`.

The file `driverversions.json` contains the highest driver version used for each device.
The brain only picks up changes to a device when its driver version increases, so the version is kept when a device mapping is deleted.
If this file is removed, it will be recreated from `neeodefinitions.json`, but the versions of deleted mappings are lost.

## Firmware

The following are notes on some of the NEEO Firmwares:

### 53.x

This is the last firmware released by NEEO.
The following changes have occurred:

1. The "Hard Buttons" labels now match the key mappings of the brain, see [Hard Buttons](#hard-buttons).
1. HOME should be changed to MENU HOME.
1. EXIT is no longer shown as "Back", use BACK for a short press of the BACK key.
1. DIGIT SEPARARTOR should be changed to DIGIT SEPARATOR.
1. CHANNEL SEARCH has been removed, the brain doesn't use it.
1. Added the missing labels for screen buttons, see [Control Buttons](#control-buttons).

Existing mappings are not changed automatically.
The brain identifies a button by its label.
When a mapping is saved, it adds new buttons to an existing device and updates the ones it knows, but never removes any.
After changing a label, delete and re-add the device on the brain to remove the old button.

### 52.10

The following changes have occurred:

1. Added support for driver version.
1. Added support for UI actions on lists.

### 51.1

The following changes have occurred:

1. Added support for the LIST type.
1. Changed internals to reflect new naming standards enforced by NEEO.
1. Updated search to provide better results (matches NEEO search perfectly now).

As of this firmware, NEEO is enforcing some internal naming standards (SDK name, device name, and sensor names).
It is **STRONGLY** recommended that you delete and re-add all the devices you have after upgrading to this version.
The old devices will still work, but there is one danger to leaving them.
As part of this firmware, there is a new "SDK Integration" found on the NEEO Brain.
Within this screen, there is a button, "Cleanup unused adapters", that will remove SDKs that have no references to them.
Unfortunately this functionality depends on the new naming standards and existing devices will be 'stranded' (and rendered non-working) since the openHAB SDK name did not match that naming standard.
According to NEEO, there is a chance that future firmware changes will continue looking for these naming standards and there may be additional issues with these devices.

### 50.x

The following changes have occurred:

1. Added support for the MUSICPLAYER type.
1. Added support to hide the label for a text field.

### 49.2

The following changes have occurred:

1. SKIP BACKWARD should be changed to PREVIOUS.
1. SKIP FORWARD should be changed to NEXT.
1. ENTER should be changed to CURSOR ENTER.
1. Added support for 'specificname' (allowing you to override the name shown in NEEO).
1. Added support for HSBType channels (creates four channels: overall, hue, brightness, and saturation).
1. Added NEEO Brain name to the Brain tab.

## Configuration

After installing this add-on, you can configure the integration using the "NEEO Integration" settings in the UI.

The options to expose all equipment (`exposeAllEquipment`) and to expose all things (`exposeAll`) are mutually exclusive, because the same items would otherwise be exposed twice.
The settings page doesn't prevent you from enabling both.
If you do, only the equipment is exposed and a warning is written to the log.

Alternatively, you can configure the settings in the file `conf/services/neeo.cfg`:

```ini
############################## openHAB NEEO Integration #############################

# Whether to expose all equipment in the semantic model by default, with the
# types that follow from the semantic tags and the item types. Equipment that is
# part of another equipment is not exposed separately.
# Can't be combined with exposeAll, if both are true only the equipment is
# exposed and a warning is logged.
# Default is 'false'.
#exposeAllEquipment=true|false

# Whether to expose all things by default (as accessories).
# Can't be combined with exposeAllEquipment, if both are true only the equipment
# is exposed and a warning is logged.
# Default is 'false'.
#exposeAll=true|false

# Whether to automatically expose things from NEEO Binding.
# Default is 'true'
#exposeNeeoBinding=true|false

# The maximum number of search results to return to the brain for any given
# search request.
# Default is 12
#searchLimit=12

# The interval (in seconds) to check the status of the brain to determine if the
# brain is reachable or not.
# Default is 10
#checkStatusInterval=10
```
