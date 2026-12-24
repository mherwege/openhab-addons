// use the light or dark mode that is selected in the main UI of openHAB
(function() {
    var systemDark = window.matchMedia('(prefers-color-scheme: dark)');
    var setMode = function() {
        var mode = 'auto';
        try {
            mode = window.localStorage.getItem('openhab.ui:theme.dark') || 'auto';
        } catch (e) {
            // no access to the settings of the browser, use the mode of the system
        }
        document.documentElement.classList.toggle('dark', mode === 'dark' || (mode !== 'light' && systemDark.matches));
    };
    setMode();
    systemDark.addEventListener('change', setMode);
    window.addEventListener('storage', setMode);
})();

var underscore = angular.module('underscore', []);
underscore.factory('_', ['$window', function($window) {
    return $window._; // assumes underscore has already been loaded on the page
}]);

angular
.module('neeo', ['ui.bootstrap', 'underscore', 'ngSanitize', 'ui.select'])
.controller('NeeoCtrl', neeoController);

neeoController.$inject = ['$scope', '$http', '$timeout', '$window', 'orderByFilter', '$uibModal', '_'];
function neeoController($scope, $http, $timeout, $window, orderBy, $uibModal, _) {

    var ctrl = this;

    ctrl.deviceTypes = [ 
        { value: "", text: "(Exclude)"}, 
        { value: "ACCESSORY", text: "Accessory"}, 
        { value: "AUDIO", text: "Audio"},
        { value: "AVRECEIVER", text: "AV waReceiver"},
        { value: "CLIMA", text: "Climate Control"},
        { value: "DVB", text: "DVB"},
        { value: "DVD", text: "DVD Player"},
        { value: "GAMECONSOLE", text: "Game Console"},
        { value: "HDMISWITCH", text: "HDMI Switch"},
        { value: "LIGHT", text: "Light"}, 
        { value: "MEDIAPLAYER", text: "Media Player"},
        { value: "MUSICPLAYER", text: "Music Player"},
        { value: "PROJECTOR", text: "Projector"},
        { value: "SOUNDBAR", text: "Soundbar"},
        { value: "THERMOSTAT", text: "Thermostat"},
        { value: "TUNER", text: "Tuner"},
        { value: "TV", text: "TV"},
        { value: "VOD", text: "Video on Demand"}
        ];

    // names the brain maps to the hard keys of the remote (keymappings.json on firmware 0.53.x)
    ctrl.hardButtons = [
        { value:"MUTE TOGGLE", text: "Mute Toggle"},
        { value:"VOLUME UP", text: "Volume Up"},
        { value:"VOLUME DOWN", text: "Volume Down"},
        { value:"CHANNEL UP", text: "Channel Up"},
        { value:"CHANNEL DOWN", text: "Channel Down"},
        { value:"CURSOR UP", text: "Cursor Up"},
        { value:"CURSOR DOWN", text: "Cursor Down"},
        { value:"CURSOR LEFT", text: "Cursor Left"},
        { value:"CURSOR RIGHT", text: "Cursor Right"},
        { value:"CURSOR ENTER", text: "Cursor Enter (OK)"},
        { value:"BACK", text: "Back"},
        { value:"EXIT", text: "Exit (Back long press, TV/DVB)"},
        { value:"GUIDE", text: "Guide (Menu short press)"},
        { value:"MENU", text: "Menu (Menu long press)"},
        { value:"MENU HOME", text: "Menu Home"},
        { value:"MENU DISC", text: "Menu Disc"},
        { value:"PLAY PAUSE", text: "Play Pause"},
        { value:"NEXT", text: "Next"},
        { value:"PREVIOUS", text: "Previous"},
        { value:"FORWARD", text: "Forward"},
        { value:"REVERSE", text: "Reverse"},
        { value:"NEXT TRACK", text: "Next Track"},
        { value:"PREVIOUS TRACK", text: "Previous Track"},
        { value:"PRESET UP", text: "Preset Up"},
        { value:"PRESET DOWN", text: "Preset Down"},
        { value:"TUNING UP", text: "Tuning Up"},
        { value:"TUNING DOWN", text: "Tuning Down"}
        ];

    // other names the brain recognizes: power steps in recipes, number keys and screen buttons (widgets.json
    // on firmware 0.53.x). Inputs (INPUT HDMI 1, ...) are free form and have to be typed.
    ctrl.controlButtons = [
        { value:"POWER ON", text: "Power On"},
        { value:"POWER OFF", text: "Power Off"},
        { value:"POWER TOGGLE", text: "Power Toggle"},
        { value:"DIGIT 0", text: "Digit 0"},
        { value:"DIGIT 1", text: "Digit 1"},
        { value:"DIGIT 2", text: "Digit 2"},
        { value:"DIGIT 3", text: "Digit 3"},
        { value:"DIGIT 4", text: "Digit 4"},
        { value:"DIGIT 5", text: "Digit 5"},
        { value:"DIGIT 6", text: "Digit 6"},
        { value:"DIGIT 7", text: "Digit 7"},
        { value:"DIGIT 8", text: "Digit 8"},
        { value:"DIGIT 9", text: "Digit 9"},
        { value:"DIGIT SEPARATOR", text: "Digit Separator"},
        { value:"PLAY", text: "Play"},
        { value:"PAUSE", text: "Pause"},
        { value:"STOP", text: "Stop"},
        { value:"PLAY PAUSE TOGGLE", text: "Play/Pause Toggle"},
        { value:"SKIP SECONDS BACKWARD", text: "Skip Seconds Backward"},
        { value:"SKIP SECONDS FORWARD", text: "Skip Seconds Forward"},
        { value:"SHUFFLE TOGGLE", text: "Shuffle Toggle"},
        { value:"REPEAT TOGGLE", text: "Repeat Toggle"},
        { value:"CLEAR QUEUE", text: "Clear Queue"},
        { value:"RECORD", text: "Record"},
        { value:"MY RECORDINGS", text: "My Recordings"},
        { value:"LIVE", text: "Live"},
        { value:"EJECT", text: "Eject"},
        { value:"OPEN/CLOSE", text: "Open/Close"},
        { value:"SUBTITLE", text: "Subtitle"},
        { value:"LANGUAGE", text: "Language"},
        { value:"INFO", text: "Info"},
        { value:"FAVORITE", text: "Favorite"},
        { value:"FUNCTION RED", text: "Red"},
        { value:"FUNCTION GREEN", text: "Green"},
        { value:"FUNCTION YELLOW", text: "Yellow"},
        { value:"FUNCTION BLUE", text: "Blue"},
        { value:"AMAZON", text: "Amazon"},
        { value:"CRACKLE", text: "Crackle"},
        { value:"GOOGLE PLAY", text: "Google Play"},
        { value:"HULU", text: "Hulu"},
        { value:"HULU PLUS", text: "Hulu Plus"},
        { value:"NETFLIX", text: "Netflix"},
        { value:"INPUT SPOTIFY", text: "Spotify"},
        { value:"VIMEO", text: "Vimeo"},
        { value:"VUDU", text: "Vudu"},
        { value:"YOU TUBE", text: "YouTube"},
        { value:"TEMP UP", text: "Temp Up"},
        { value:"TEMP DOWN", text: "Temp Down"},
        { value:"FAN SPEED", text: "Fan Speed"},
        { value:"FAN SPEED UP", text: "Fan Speed Up"},
        { value:"FAN SPEED DOWN", text: "Fan Speed Down"},
        { value:"MODE", text: "Mode"},
        { value:"POLLEN MODE", text: "Pollen Mode"},
        { value:"TOBACCO MODE", text: "Tobacco Mode"},
        { value:"ION", text: "Ion"},
        { value:"OSCILLATION", text: "Oscillation"},
        { value:"TIME", text: "Time"},
        { value:"BOX OFFICE", text: "Box Office"},
        { value:"SKY", text: "Sky"},
        { value:"SERVICES", text: "Services"},
        { value:"INTERACTIVE", text: "Interactive"}
        ];

    ctrl.dualButtons = [
        { value:"POWERONOFF", text: "Power On/Off"},
        { value:"VOLUMES", text: "Volume Up/Down"},
        { value:"CHANNELS", text: "Channel Up/Down"},
        { value:"CURSORUPDOWN", text: "Keypad Up/Down"},
        { value:"CURSORLEFTRIGHT", text: "Keypad Left/Right"}
        ];
    
    ctrl.isSpecialButton = function(channel) {
        if (channel.label == undefined) return false;
        var ulabel = channel.label.toLowerCase();
        return _.find(ctrl.hardButtons, function(l) { return l.value.toLowerCase() === ulabel; }) !== undefined 
        || _.find(ctrl.controlButtons, function(l) { return l.value.toLowerCase() === ulabel; }) !== undefined;
    }

    ctrl.isButton = function(channel) {
        return channel.isReadOnly !== true;
    }

    ctrl.isImageUrl = function(channel) {
        return _.find(channel.acceptedCommandTypes, function(type) {            
            return type === "stringtype";
        }) !== undefined;
    }

    ctrl.isList = function(channel) {
        if (channel.isReadOnly === true) {
            return false;
        }

        return _.find(channel.acceptedCommandTypes, function(type) {            
            return type === "stringtype" || type === "decimaltype" || type === "quantitytype";
        }) !== undefined;
    }

    ctrl.isSwitch = function(channel) {
        if (channel.isReadOnly === true) {
            return false;
        }

        return _.find(channel.acceptedCommandTypes, function(type) {            
            return ["onofftype", "increasedecreasetype", "nextprevioustype","openclosedtype","playpausetype","rewindfastforwardtype","stopmovetype","updowntype"].includes(type);
        }) !== undefined;
    }

    ctrl.isSlider = function(channel) {
        return channel.isReadOnly === true ? false : (channel.acceptedCommandTypes.includes("decimaltype") || channel.acceptedCommandTypes.includes("percenttype")|| channel.acceptedCommandTypes.includes("hsbtype")|| channel.acceptedCommandTypes.includes("quantitytype"));
    }

    ctrl.isHsb = function(channel) {
        return channel.isReadOnly === true ? false : (channel.acceptedCommandTypes.includes("hsbtype"));
    }

    ctrl.isPower = function(channel) {
        return channel.acceptedCommandTypes.includes("onofftype");
    }

    ctrl.isSensor = function(channel) {
        return true; // anything can be a sensor
    }

    ctrl.isRangeSensor = function(channel) {
        return (channel.acceptedCommandTypes.includes("decimaltype") || channel.acceptedCommandTypes.includes("percenttype")|| channel.acceptedCommandTypes.includes("hsbtype")|| channel.acceptedCommandTypes.includes("quantitytype"));
    }
    
    ctrl.isBinarySensor = function(channel) {
        return (channel.acceptedCommandTypes.includes("onofftype") 
                || channel.acceptedCommandTypes.includes("increasedecreasetype") 
                || channel.acceptedCommandTypes.includes("nextprevioustype") 
                || channel.acceptedCommandTypes.includes("openclosedtype") 
                || channel.acceptedCommandTypes.includes("playpausetype") 
                || channel.acceptedCommandTypes.includes("rewindfastforwardtype") 
                || channel.acceptedCommandTypes.includes("updowntype") 
                || channel.acceptedCommandTypes.includes("stopmovetype"));
    }
    
    ctrl.addVirtualDevice = function() {
        $http.get("neeostatus/getvirtualdevice")
        .then(function(response) {
            if (response.data.success === true) {
                var newDevice = response.data.device;
                ctrl.devices.splice(0,0,newDevice);
                ctrl.oldDevices.splice(0,0,undefined);
            } else {
                $.jGrowl("Error getting new custom device: " + response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
            }
        }
        , function(response) {
            $.jGrowl("Error getting new custom device: " + response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
        });
    }
    
    // the names of the other equipment and things that expose the same items, by device uid
    ctrl.duplicates = {};

    var updateDuplicates = function() {
        var isIncluded = (el)=>el.type !== undefined && el.type !== null && el.type !== "";
        var byItem = {};
        var exposed = ctrl.devices.filter((device)=>isIncluded(device) && !ctrl.isVirtualDevice(device));
        var forEachItem = function(callback) {
            exposed.forEach(function(device) {
                device.channels.filter((channel)=>channel.kind === "item" && isIncluded(channel))
                    .forEach((channel)=>callback(device, channel.itemName));
            });
        };
        forEachItem((device, itemName)=>(byItem[itemName] = byItem[itemName] || new Set()).add(device));

        var duplicates = {};
        forEachItem(function(device, itemName) {
            byItem[itemName].forEach(function(other) {
                if (other !== device) {
                    (duplicates[device.uid] = duplicates[device.uid] || new Set()).add(other.name);
                }
            });
        });
        ctrl.duplicates = {};
        Object.keys(duplicates).forEach((uid)=>ctrl.duplicates[uid] = Array.from(duplicates[uid]).join(", "));
    }

    $scope.$watch(function() { return ctrl.devices; }, function(nv, ov) {
        updateDuplicates();
        for(var d = ctrl.devices.length - 1; d>=0; d--) {
            var device = ctrl.devices[d];
            var oldDevice = ctrl.oldDevices[d];
            
            // Delete our made up properties to prevent equals from checking htem
            delete device.hasChanges;
            delete device.isNewDevice;
            
            device.hasChanges = !angular.equals(device, oldDevice);
            device.isNewDevice = oldDevice === undefined;
        }
    }, true);
    
    
    ctrl.deleteDevice = function(device) {
        for(var i = ctrl.devices.length - 1; i>=0;i--) {
            if (ctrl.devices[i] === device) {
                if (!device.isNewDevice) {
                    $http.post("neeostatus/deletedevice", device.uid)
                    .then(function(response) {
                        if (response.data.success === true) {
                            ctrl.devices.splice(i, 1);
                            ctrl.oldDevices.splice(i, 1);
                            
                            if (ctrl.selectedDevice === device) {
                                ctrl.selectedDevice = undefined;
                            }
                        } else {
                            $.jGrowl(response.data.message, {theme : 'jgrowl-error'});
                        }
                    }, function(response) {
                        $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error'});
                    })
                } else {
                    ctrl.devices.splice(i, 1);
                    ctrl.oldDevices.splice(i, 1);
                    
                    if (ctrl.selectedDevice === device) {
                        ctrl.selectedDevice = undefined;
                    }
                }
                break;
            }
        }
    }
    
    ctrl.showRulesTemplate = function(device) {
        $http.post("neeostatus/exportrules", device.uid)
        .then(function(response) {
            if (response.data.success === false) {
                $.jGrowl(response.data.message, {theme : 'jgrowl-error'});
                return;
            }
            openTemplate($uibModal, {
                title: 'Rules for the triggers',
                variants: [
                    {
                        name: 'Rule in the UI',
                        hint: 'Create a new rule in the openHAB UI, open its Code tab, choose YAML and replace everything by this code.',
                        code: response.data.uiRule
                    },
                    {
                        name: 'Script file',
                        hint: 'Put this file in the folder automation/js of your openHAB configuration.',
                        code: response.data.file,
                        fileName: device.name + '.js'
                    }
                ]
            });
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error'});
        })
    }

    ctrl.brainStatuses = [];
    ctrl.selectedBrainId = undefined;

    ctrl.devices = [];
    ctrl.oldDevices = [];
    ctrl.selectedDevice = undefined;

    $scope.$watch(function() { return ctrl.brainStatuses; }, function(nv, ov) {
        var brainIds = [ { value: "all", text: "All Brains" }];
        if (nv !== undefined) {
            for(var i = nv.length -1; i>=0; i--) {
                brainIds.push({ value: nv[i].brainId, text: nv[i].brainId })
            }
        }
    }, true)

    ctrl.isVirtualDevice = function(device) {
        // MUST match NeeoConstants.java
        return device.uid.startsWith("neeo_io:") && !ctrl.isEquipment(device);
    }

    ctrl.isEquipment = function(device) {
        // MUST match NeeoConstants.java
        return device.uid.startsWith("neeo_io:equipment:");
    }

    ctrl.getSection = function(device) {
        if (device.isNewDevice) {
            return "New (Unsaved) Devices";
        }
        if (ctrl.isEquipment(device)) {
            return "openHAB Equipment";
        }
        return ctrl.isVirtualDevice(device) ? "Custom Devices" : "openHAB Things";
    }

    var sections = ["New (Unsaved) Devices", "openHAB Equipment", "openHAB Things", "Custom Devices"];

    // sorts the devices by section and name, together with their saved state
    var sortDevices = function() {
        var rows = ctrl.devices.map((device, idx)=>({ device: device, oldDevice: ctrl.oldDevices[idx] }));
        rows = orderBy(rows, [(row)=>sections.indexOf(ctrl.getSection(row.device)), "device.name"]);
        ctrl.devices = rows.map((row)=>row.device);
        ctrl.oldDevices = rows.map((row)=>row.oldDevice);
    }

    // fills in the types that follow from the semantic model, for everything that is still excluded
    ctrl.useSuggestedTypes = function(device) {
        if (!device.type) {
            device.type = device.suggestedType;
        }
        device.channels.forEach(function(channel) {
            if (!channel.type && channel.suggestedType) {
                channel.type = channel.suggestedType;
                if (channel.type === "textlabel" && channel.labelVisible === undefined) {
                    channel.labelVisible = true;
                }
            }
        });
        ctrl.selectedDevice = device;
    }
    
    ctrl.selectDevice = function(device) {
        if (ctrl.selectedDevice == device) {
            ctrl.selectedDevice = undefined;
        } else {
            ctrl.selectedDevice = device;
        }
    }


    var isSamePart = function(channel, other) {
        return channel.kind === other.kind && channel.itemName === other.itemName && channel.subType === other.subType;
    }

    ctrl.addChannel = function(device, channel) {
        // the parts of a color item (hue, saturation and brightness) are numbered separately
        var numbers = device.channels.filter((el)=>isSamePart(el, channel)).map((el)=>el.channelNbr);
        var maxNbr = Math.max(0, ...numbers);
        
        var newChannel = jQuery.extend(true, {}, channel);
        
        newChannel.channelNbr = maxNbr +1;
        device.channels.push(newChannel);
    }
    
    ctrl.addTriggerChannel = function(device) {
        var newChannel = {
                kind: "trigger",
                itemName: "",
                channelNbr: 1,
                type: "button",
                label: "",
                value: ""
        };
        
        // make selected if not
        if (ctrl.selectedDevice !== device) {
            ctrl.selectedDevice = device;
        }
        
        device.channels.push(newChannel);
    }
    
    ctrl.removeChannel = function(device, channel) {
        if (!ctrl.isVirtualDevice(device) && channel.kind === 'item' && channel.channelNbr === 1) {
            $.jGrowl("Cannot remove the root channel number (1)", {theme : 'jgrowl-error'});
        } else {
            for(var x = device.channels.length - 1; x>=0;x--) {
                if (device.channels[x] == channel) {
                    device.channels.splice(x, 1);
                    break;
                }
            }
            
            // If we had multiple channels and we deleted channel nbr 1,
            // make the earliest channel of the same item (part) number 1
            if (ctrl.isVirtualDevice(device) && channel.channelNbr === 1) {
                var max = device.channels.length;
                for(var x = 0; x < max; x++) {
                    if (isSamePart(device.channels[x], channel)) {
                        device.channels[x].channelNbr = 1;
                        break;
                    }
                }
            }
        }
    }
    
    ctrl.hasChannel = function(device, channelKind) {
        if (device == null || device == undefined) {
            return false;
        }
        
        return device.channels.find((el)=>el.kind === channelKind) !== undefined;
    }
    
    ctrl.getChannels = function(device, channelKind) {
        var channels = device.channels.filter((el)=>el.kind === channelKind);
        return channelKind === "trigger" ? channels : orderBy(channels, ["itemName", "channelNbr"]);
    }
    
    var handleDeviceOverlay = function(device, newDevice) {
        for(var x = ctrl.devices.length - 1; x >= 0; x--) {
            if (ctrl.devices[x] === device) {
                ctrl.devices[x] = newDevice;
                ctrl.oldDevices[x] = _.cloneDeep(newDevice);
                if (ctrl.selectedDevice === device) {
                    ctrl.selectedDevice = newDevice;
                }
                break;
            }
        }        
    }

    ctrl.restoreDevice = function(device) {
        $http.post("neeostatus/restoredevice", device.uid)
        .then(function(response) {
            if (response.data.success === true) {
                handleDeviceOverlay(device, response.data.device);
            } else {
                $.jGrowl(response.data.message, {theme : 'jgrowl-error'});
            }
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error'});
        })    
    }
    
    ctrl.refreshDevice = function(device) {
        $http.post("neeostatus/refreshdevice", device.uid)
        .then(function(response) {
            if (response.data.success === true) {
                handleDeviceOverlay(device, response.data.device);
            } else {
                $.jGrowl(response.data.message, {theme : 'jgrowl-error'});
            }
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error'});
        })
    }
    
    ctrl.saveDevice = function(device) {
        $("div.jGrowl").jGrowl("close"); // close all messages
        device.driverVersion = device.driverVersion + 1;
        $http.post("neeostatus/updatedevice", device)
        .then(function(response) {
            if (response.data.success === true) {
                // the server may have raised the driver version (it never goes backwards)
                if (response.data.device !== undefined && response.data.device !== null) {
                    device.driverVersion = response.data.device.driverVersion;
                    device.brainUid = response.data.device.brainUid;
                    var isRenamed = response.data.device.adapterName !== device.adapterName;
                    device.adapterName = response.data.device.adapterName;
                    if (device.adapterName && isRenamed) {
                        $.jGrowl("The brain can't distinguish '" + device.name + "' from another device, so its UID on the brain is now " + device.brainUid + ". If it was already on the brain, delete it there and add it again.", {sticky: true});
                    }
                }
                delete device.hasChanges;
                delete device.isNewDevice;

                var idx = _.indexOf(ctrl.devices, device);
                if (idx >=0) {
                    ctrl.oldDevices[idx] = _.cloneDeep(device);
                    sortDevices(); // a new device moves to its section
                }
                if (device.keys !== undefined && device.keys.length > 0) {
                    $.jGrowl("'" + device.name + "' was saved but you'll need to drop and re-add the device on the brain if you deleted or made changes (adding new items or changing lists will be active immediately).");
                }
            } else {
                $.jGrowl(response.data.message, {theme : 'jgrowl-error', sticky: true});
            }
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
        })
    }
    
    ctrl.blinkLed = function(brainId) {
        $http.get("neeostatus/blinkled?brainid=" + brainId)
        .then(function(response) {
            if (response.data.success === true) {
                // do nothing
            } else {
                $.jGrowl(response.data.message, {theme : 'jgrowl-error', sticky: true});
            }
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
        })
    }

    ctrl.showEui = function(brainUrl) {
        var idx = brainUrl.lastIndexOf(":");
        var baseUrl = brainUrl.substring(0, idx);
        $window.open(baseUrl + ":3200/eui");        
    }
    
    ctrl.showLog = function(brainId) {
        $http.get("neeostatus/getlog?brainid=" + brainId)
        .then(function(response) {
            if (response.data.success === true) {
                var modalInstance = $uibModal.open({
                    ariaLabelledBy: 'showLog-title',
                    ariaDescribedBy: 'showLog-body',
                    templateUrl: 'showlog.html',
                    controller: 'ShowLog',
                    controllerAs: '$ctrl',
                    windowClass: 'app-modal-log',
                    resolve: {
                      log: function () {
                        return response.data.message;
                      }
                    }
                  });

            } else {
                $.jGrowl(response.data.message, {theme : 'jgrowl-error', sticky: true});
            }
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
        })
    }

    var addBrainLoginKey = "openhab.neeo:addBrainLogin";
    var addBrainToken = null;
    var addBrainSigningIn = false;

    function base64Url(bytes) {
        return $window.btoa(String.fromCharCode.apply(null, bytes))
            .replace(/\+/g, "-").replace(/\//g, "_").replace(/=+$/, "");
    }

    function addBrainCallbackUrl() {
        return $window.location.origin + $window.location.pathname;
    }

    function showAddBrainSignInError() {
        $.jGrowl("Could not sign in to openHAB. Select Add Brain to try again.",
            {theme: "jgrowl-error", sticky: true});
    }

    function signInToAddBrain() {
        try {
            var verifier = base64Url($window.crypto.getRandomValues(new Uint8Array(32)));
            var state = base64Url($window.crypto.getRandomValues(new Uint8Array(32)));
            var redirectUri = addBrainCallbackUrl();
            var parameters = new URLSearchParams({
                response_type: "code",
                client_id: redirectUri,
                redirect_uri: redirectUri,
                scope: "admin",
                code_challenge_method: "S256",
                code_challenge: base64Url($window.sha256.array(verifier)),
                state: state
            });

            $window.sessionStorage.setItem(addBrainLoginKey, JSON.stringify({state: state, verifier: verifier}));
            addBrainSigningIn = true;
            $window.location.assign("/auth?" + parameters.toString());
        } catch (error) {
            addBrainSigningIn = false;
            showAddBrainSignInError();
        }
    }

    function finishAddBrainSignIn() {
        var callbackUrl = new URL($window.location.href);
        var code = callbackUrl.searchParams.get("code");
        var error = callbackUrl.searchParams.get("error");
        if (code === null && error === null) {
            return;
        }

        var state = callbackUrl.searchParams.get("state");
        callbackUrl.searchParams.delete("code");
        callbackUrl.searchParams.delete("error");
        callbackUrl.searchParams.delete("state");
        $window.history.replaceState(null, "", callbackUrl.href);

        var login = JSON.parse($window.sessionStorage.getItem(addBrainLoginKey));
        $window.sessionStorage.removeItem(addBrainLoginKey);
        if (!login || !code || error || login.state !== state) {
            showAddBrainSignInError();
            return;
        }

        var redirectUri = addBrainCallbackUrl();
        var parameters = new URLSearchParams({
            grant_type: "authorization_code",
            client_id: redirectUri,
            redirect_uri: redirectUri,
            code: code,
            code_verifier: login.verifier
        });
        addBrainSigningIn = true;
        $http.post("/rest/auth/token", parameters.toString(), {
            headers: {"Content-Type": "application/x-www-form-urlencoded"}
        }).then(function(response) {
            var token = response.data && response.data.access_token;
            if (typeof token === "string" && token) {
                addBrainToken = token;
                $.jGrowl("Signed in to openHAB. Select Add Brain to enter the address.");
            } else {
                showAddBrainSignInError();
            }
        }, showAddBrainSignInError).finally(function() {
            addBrainSigningIn = false;
        });
    }

    ctrl.addBrain = function() {
        if (addBrainSigningIn) {
            return;
        }
        if (!addBrainToken) {
            signInToAddBrain();
            return;
        }
        var ipAddress = prompt("Please enter the IP Address of the NEEO brain:", "");
        if (ipAddress !== null && ipAddress !== "") {
            ctrl.isRefreshingBrains = true;
            var headers = $window.document.cookie.indexOf("X-OPENHAB-AUTH-HEADER") >= 0
                ? {"X-OPENHAB-TOKEN": addBrainToken}
                : {"Authorization": "Bearer " + addBrainToken};
            $http.post("neeostatus/addbrain", { brainIp: ipAddress }, {headers: headers})
            .then(function(response) {
                if (response.data.success === true) {
                    ctrl.getBrainStatuses();
                } else {
                    $.jGrowl(response.data.message, {theme : 'jgrowl-error', sticky: true});
                }
                ctrl.isRefreshingBrains = false;
            }, function(response) {
                if (response.status === 401) {
                    addBrainToken = null;
                    $.jGrowl("Your openHAB sign-in expired. Select Add Brain to sign in again.",
                        {theme: "jgrowl-error", sticky: true});
                } else if (response.status === 403) {
                    addBrainToken = null;
                    $.jGrowl("Sign in with an openHAB administrator account to add a Brain.",
                        {theme: "jgrowl-error", sticky: true});
                } else {
                    $.jGrowl(response.status + " " + response.statusText, {theme: "jgrowl-error", sticky: true});
                }
                ctrl.isRefreshingBrains = false;
            })
        }
    }

    ctrl.removeBrain = function(brainId) {
        if (confirm("Are you sure you wish to delete this brain?")) {
            ctrl.isRefreshingBrains = true;
            $http.post("neeostatus/removebrain", { brainId: brainId })
            .then(function(response) {
                if (response.data.success === true) {
                    for(var i = ctrl.brainStatuses.length - 1; i>=0; i--) {
                        if (ctrl.brainStatuses[i].brainId === brainId) {
                            ctrl.brainStatuses.splice(i, 1);
                        }
                    }  
                } else {
                    $.jGrowl(response.data.message, {theme : 'jgrowl-error', sticky: true});
                }
                ctrl.isRefreshingBrains = false;
            }, function(response) {
                $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
                ctrl.isRefreshingBrains = false;
            })
        }
    }

    ctrl.isRefreshingDevices = false;
    ctrl.getDevices = function() {
        var pendingChanges = false;
        for(var i = ctrl.devices.length - 1; i>=0; i--) {
            var device = ctrl.devices[i];
            if (device.hasChanges === true) {
                pendingChanges = true;
                break;
            }
        }
        
        if (pendingChanges && !confirm("You have pending changes - are you sure you want to LOSE those changes and refresh?")) {
            return; 
        }
        
        ctrl.isRefreshingDevices = true;
        ctrl.devices = [];
        ctrl.oldDevices = [];
        
        $http.get("neeostatus/thingstatus")
        .then(function(response) {
            var data = response.data;
            // update insert
            for(var i = data.length - 1; i>=0; i--) {
                
                var device = data[i];                
                device.channels = orderBy(device.channels, ["itemName", "channelNbr"]);
                ctrl.devices.push(device);
            }
            ctrl.isRefreshingDevices = false;
            
            ctrl.oldDevices = _.cloneDeep(ctrl.devices);
            sortDevices();
        }
        , function(response) {
            ctrl.devices = [];
            ctrl.oldDevices = [];
            ctrl.isRefreshingDevices = false;
        });
        
        ctrl.getItems();
    }

    ctrl.isRefreshingBrains = false;
    ctrl.getBrainStatuses = function() {
        ctrl.isRefreshingBrains = true;
        ctrl.brainStatuses = [];
        $http.get("neeostatus/brainstatus")
        .then(function(response) {
            var data = response.data;
            for(var i = data.length - 1; i>=0; i--) {
                ctrl.brainStatuses.push(data[i]);
            }
            ctrl.isRefreshingBrains = false;
        }
        , function(data) {
            ctrl.brainStatuses = [];
            ctrl.isRefreshingBrains = false;
        });
    }
    
    ctrl.thingSearch = undefined;
    ctrl.clearSearch = function() { ctrl.thingSearch = undefined; }
    
    ctrl.items = [];
    ctrl.selectedItems = [];
    
    ctrl.getItems = function() {
        $http.get("/rest/items")
        .then(function(response) {
            if (response.status === 200) {
                ctrl.items = response.data;
            } else {
                $.jGrowl("Error retrieving items: " + response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
            }
        }
        , function(data) {
            ctrl.items = [];
        });
    }
    
    ctrl.addVirtualItems = function(device) {
        var modalInstance = $uibModal.open({
            ariaLabelledBy: 'addItems-title',
            ariaDescribedBy: 'addItems-body',
            templateUrl: 'additems.html',
            controller: 'AddItemsInstanceCtrl',
            controllerAs: '$ctrl',
            resolve: {
              items: function () {
                return ctrl.items;
              },
              devices: function () {
                  return ctrl.devices;
              }
            },
            windowClass: 'app-modal-virtualitems'
          });
        
        modalInstance.result.then(function (selectedItems) {
            // make selected if not
            if (ctrl.selectedDevice !== device) {
                ctrl.selectedDevice = device;
            }
            
            var len = selectedItems.length;
            for(var x = 0; x < len; x++) {
                var itemName = selectedItems[x];
                $http.get("neeostatus/getchannel?itemname=" + encodeURIComponent(itemName))
                .then(function(response) {
                    var data = response.data;
                    if (response.data.success === true) {
                        var channels = response.data.channels;
                        for(var x = 0; x < channels.length; x++) {
                            ctrl.addChannel(device, channels[x]);
                        }
                    } else {
                        $.jGrowl("Error getting channel (" + itemName + "): " + response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
                    }
                }
                , function(response) {
                    $.jGrowl("Error getting channel (" + itemName + "): " + response.status + " " + response.statusText, {theme : 'jgrowl-error', sticky: true});
                });
            }
          }, function () {

          });
    }
    
    ctrl.showAdvancedProperties = function(device) {
        var modalInstance = $uibModal.open({
            ariaLabelledBy: 'advProp-title',
            ariaDescribedBy: 'advProp-body',
            templateUrl: 'advancedProperties.html',
            controller: 'AdvanceProperties',
            controllerAs: '$ctrl',
            resolve: {
              device: function () {
                return device;
              }
            },
            windowClass: 'app-modal-advancedProperties'
          });
        
        modalInstance.result.then(function (props) {
            // empty when cleared or not a valid number, keep the current version then
            if (Number.isInteger(props.driverVersion)) {
                device.driverVersion = props.driverVersion;
            }
            device.specificName = props.specificName;
            device.iconName = props.iconName;
            device.timing.standbyCommandDelay = props.timing.standbyCommandDelay;
            device.timing.sourceSwitchDelay = props.timing.sourceSwitchDelay;
            device.timing.shutdownDelay = props.timing.shutdownDelay;
            device.deviceCapabilities = props.deviceCapabilities.slice();
          }, function() {
              
          });
    }
    
    ctrl.showListItems = function(channel) {
        var modalInstance = $uibModal.open({
            ariaLabelledBy: 'listItems-title',
            ariaDescribedBy: 'listItems-body',
            templateUrl: 'listItems.html',
            controller: 'ListItems',
            controllerAs: '$ctrl',
            resolve: {
              channel: function () {
                return channel;
              }
            }
          });
        modalInstance.result.then(function (list) {
            channel.listItems = _.cloneDeep(list.items);
            channel.listSource = list.source;
            channel.listOptionsAction = list.optionsAction;
            channel.listTransformation = list.transformation;
            
          }, function () {

          });
    }


    finishAddBrainSignIn();
    $timeout(function() { ctrl.getBrainStatuses(); }, 1000);
    $timeout(function() { ctrl.getDevices(); }, 1000);
};

angular.module('ui.bootstrap').controller('AddItemsInstanceCtrl', function ($scope, $uibModalInstance, items, devices) {
    var $ctrl = this;
    
    $ctrl.selectedDevice = undefined;
    
    $ctrl.newItems = [""];
    
    $ctrl.devices = devices;
    $ctrl.items = items;
    
    $ctrl.isImporting = false;
    
    $ctrl.addNewItem = function() {
        $ctrl.newItems.push("");
    }
    
    $ctrl.deleteNewItem = function(idx) {
        $ctrl.newItems.splice(idx, 1);
    }
    
    $ctrl.deleteAllNewItems = function() {
        if (confirm("Are you sure you wish to delete all items?")) {
            $ctrl.newItems = [""];
        }
    }
    
    $ctrl.addThingItems = function() {
        if ($ctrl.selectedDevice !== undefined) {
            // get rid of default row if only one specified
            if ($ctrl.newItems.length == 1 && $ctrl.newItems[0] == "") {
                $ctrl.newItems = [];
            }
            
            // an item can have several channels
            $ctrl.selectedDevice.channels.filter((chnl)=>chnl.kind === "item" && chnl.channelNbr === 1).forEach(function(chnl) {
                if (!$ctrl.newItems.includes(chnl.itemName)) {
                    $ctrl.newItems.push(chnl.itemName);
                }
            });
        }
    }
    
    $scope.importItems = function(element) {
        var itemsFile = element.files[0];
        var reader = new FileReader();
        $scope.$apply(function() {
            $ctrl.isImporting = true;
        });
        
        reader.onload = function(e) {
            $scope.$apply(function() {
                var data = e.target.result;
                
                // get rid of default row if only one specified
                if ($ctrl.newItems.length == 1 && $ctrl.newItems[0] == "") {
                    $ctrl.newItems = [];
                }
                
                // note: will screwup on something like: itemType itemName "label //stuff"...
                // but we don't care because we only care about the itemName
                var cmnts = /^\s*((\/\*[\w\'\s\r\n\*]*\*\/)|(\/\/.*$)|(\<![\-\-\s\w\>\/]*\>))\s*/gm;
                data = data.replace(cmnts, "");
                
                // uuuuuggglllyyy
                var itemRegex = /([A-Za-z0-9_:]+(?:\([A-Za-z, ]*\))*)\s+(\w+)\s*(".*?")?\s*(<.*?>)?\s*(\(.*?\))?\s*(\[.*?\])?\s*({.*?})?/g;
                var match;
                while(match = itemRegex.exec(data)) {
                    var itemName = match[2];
                    if (itemName != undefined) {
                        $ctrl.newItems.push(itemName);
                    }
                }
                $ctrl.isImporting = false;
                
                element.value = "";
            });
        };
        reader.readAsText(itemsFile);
    };
    
    $ctrl.ok = function () {
      var newItems = [];
      var max = $ctrl.newItems.length;
      for(var i = 0; i < max; i++) {
          var newItem = $ctrl.newItems[i];
          if (newItem !== undefined && newItem !== null && newItem.trim() !== "") {
              newItems.push(newItem.trim());
          }
      }
      $uibModalInstance.close(newItems);
    };

    $ctrl.cancel = function () {
      $uibModalInstance.dismiss('cancel');
    };
  });


angular.module('ui.bootstrap').controller('AdvanceProperties', function ($scope, $uibModalInstance, device) {
    var $ctrl = this;
    
    $ctrl.imageNames = [
        { value : "account" },
        { value : "action" },
        { value : "add" },
        { value : "add-3" },
        { value : "add-3-1" },
        { value : "alarm-clock" },
        { value : "alert-1" },
        { value : "align-justify" },
        { value : "arrange-4-2" },
        { value : "arrow-65" },
        { value : "arrow-66" },
        { value : "arrow-67" },
        { value : "arrow-68" },
        { value : "arrow-left-2" },
        { value : "audio" },
        { value : "av-receiver" },
        { value : "avr" },
        { value : "avreceiver" },
        { value : "award-1" },
        { value : "award-2" },
        { value : "award-3" },
        { value : "award-4" },
        { value : "award-5" },
        { value : "award-6" },
        { value : "back" },
        { value : "backward" },
        { value : "backward-2" },
        { value : "balloon" },
        { value : "battery-charging" },
        { value : "bed" },
        { value : "bedroom" },
        { value : "beer" },
        { value : "bomb" },
        { value : "books-2" },
        { value : "brightness" },
        { value : "brightness-high" },
        { value : "cable" },
        { value : "camera-symbol-1" },
        { value : "cctv-1" },
        { value : "cd-1" },
        { value : "channel-down" },
        { value : "channel-up" },
        { value : "chat-2" },
        { value : "checkmark" },
        { value : "checkmark-empty" },
        { value : "cheese-1" },
        { value : "chef-hat-1" },
        { value : "chevron-down" },
        { value : "chevron-left-thick" },
        { value : "chevron-right-thick" },
        { value : "chevron-up" },
        { value : "clear-input" },
        { value : "clima" },
        { value : "cloud-sync" },
        { value : "cocktail-2" },
        { value : "coffee-cup-1" },
        { value : "color-brightness" },
        { value : "cube" },
        { value : "cursor-down" },
        { value : "cursor-left" },
        { value : "cursor-right" },
        { value : "cursor-up" },
        { value : "customize" },
        { value : "degree" },
        { value : "delete" },
        { value : "delete-3" },
        { value : "delete-3-1" },
        { value : "device" },
        { value : "device-apple-tv" },
        { value : "device-sensor-light" },
        { value : "device-sonos" },
        { value : "door" },
        { value : "dvb" },
        { value : "dvd-player" },
        { value : "edit" },
        { value : "edit-2" },
        { value : "edit-marker" },
        { value : "enter" },
        { value : "error" },
        { value : "flower" },
        { value : "folder-media" },
        { value : "folder-music" },
        { value : "forward" },
        { value : "forward-2" },
        { value : "full-moon" },
        { value : "function-blue" },
        { value : "function-green" },
        { value : "function-red" },
        { value : "function-yellow" },
        { value : "garage" },
        { value : "gramophone-record" },
        { value : "hammer-2" },
        { value : "hand-like-2" },
        { value : "hand-touch-2" },
        { value : "hdmiswitch" },
        { value : "header" },
        { value : "heart-2" },
        { value : "help" },
        { value : "home" },
        { value : "hotspot-1" },
        { value : "ir-remote" },
        { value : "joystick-3" },
        { value : "key-1" },
        { value : "keypad" },
        { value : "kitchen" },
        { value : "lamp-4" },
        { value : "large" },
        { value : "library" },
        { value : "light-eco" },
        { value : "lightbulb-1" },
        { value : "list-3" },
        { value : "list-3-1" },
        { value : "love" },
        { value : "magnifier" },
        { value : "mail" },
        { value : "mail-2" },
        { value : "menu" },
        { value : "message" },
        { value : "minus-3" },
        { value : "more" },
        { value : "move" },
        { value : "move-vertical-2" },
        { value : "move-vertical-2-1" },
        { value : "movie-play-2" },
        { value : "music" },
        { value : "music-note-3" },
        { value : "mute-off" },
        { value : "mute-on" },
        { value : "mute-onoff" },
        { value : "mute-toggle" },
        { value : "my-recordings" },
        { value : "navdown" },
        { value : "navicon" },
        { value : "navleft" },
        { value : "navright" },
        { value : "navup" },
        { value : "neeo-recipe-0-4" },
        { value : "neeo-recipe-1-4" },
        { value : "neeo-recipe-2-4" },
        { value : "neeo-recipe-3-4" },
        { value : "neeo-recipe-4-4" },
        { value : "next-2" },
        { value : "next-track" },
        { value : "notes-1" },
        { value : "numeric-keypad" },
        { value : "ok" },
        { value : "open" },
        { value : "order" },
        { value : "pacman" },
        { value : "pause" },
        { value : "pause-2" },
        { value : "pizza" },
        { value : "play" },
        { value : "play-2" },
        { value : "play-pause-toggle" },
        { value : "playing" },
        { value : "playlist" },
        { value : "plug-slot" },
        { value : "plugin-1" },
        { value : "pop-corn" },
        { value : "power-5" },
        { value : "power-off" },
        { value : "power-on" },
        { value : "power-onoff" },
        { value : "power-toggle" },
        { value : "preset-down" },
        { value : "preset-up" },
        { value : "previous-2" },
        { value : "previous-track" },
        { value : "profile-1" },
        { value : "projector" },
        { value : "radio-1" },
        { value : "rec" },
        { value : "recipe" },
        { value : "record" },
        { value : "record-2" },
        { value : "record-2-1" },
        { value : "recordings" },
        { value : "recycle" },
        { value : "refresh" },
        { value : "remote" },
        { value : "remove" },
        { value : "reorder" },
        { value : "reset" },
        { value : "restore" },
        { value : "reverse" },
        { value : "room" },
        { value : "router" },
        { value : "scenario" },
        { value : "screen-3" },
        { value : "script" },
        { value : "search" },
        { value : "setting-adjustment" },
        { value : "settings" },
        { value : "shortcut" },
        { value : "show-more" },
        { value : "shuffle" },
        { value : "size-normal" },
        { value : "skip-backward" },
        { value : "skip-forward" },
        { value : "small" },
        { value : "smartphone" },
        { value : "snorkel" },
        { value : "sofa-1" },
        { value : "sofa-3" },
        { value : "sonos" },
        { value : "soundbar" },
        { value : "speaker-2" },
        { value : "star-2" },
        { value : "stop" },
        { value : "stop-2" },
        { value : "streamline-large" },
        { value : "study" },
        { value : "sync-2" },
        { value : "target-temp-decrease" },
        { value : "target-temp-high-decrease" },
        { value : "target-temp-high-increase" },
        { value : "target-temp-increase" },
        { value : "target-temp-low-decrease" },
        { value : "target-temp-low-increase" },
        { value : "text-wrapping-3" },
        { value : "thermometer-high" },
        { value : "thermometer-low" },
        { value : "thermometer-medium" },
        { value : "thermostat" },
        { value : "thumbnails-2" },
        { value : "transport-backward" },
        { value : "transport-forward" },
        { value : "tune-down" },
        { value : "tune-up" },
        { value : "tuner" },
        { value : "tv" },
        { value : "update" },
        { value : "virus" },
        { value : "vod" },
        { value : "volume-down" },
        { value : "volume-down-2" },
        { value : "volume-medium" },
        { value : "volume-medium-1" },
        { value : "volume-minus" },
        { value : "volume-mute" },
        { value : "volume-mute-1" },
        { value : "volume-plus" },
        { value : "volume-up" },
        { value : "volume-up-2" },
        { value : "warning" },
        { value : "webcam" },
        { value : "wifi" },
        { value : "wireless-router-2" },
        { value : "z-wave" },
        { value : "zwave" }
        ];
    
    $ctrl.props = {
        name: device.name,
        driverVersion: device.driverVersion,
        specificName: device.specificName,
        iconName: device.iconName,
        timing: {
            standbyCommandDelay : device.timing.standbyCommandDelay,
            sourceSwitchDelay : device.timing.sourceSwitchDelay,
            shutdownDelay : device.timing.shutdownDelay
        },
        deviceCapabilities : device.deviceCapabilities.slice()
    };
    
    $ctrl.isAlwaysOn = function() {
        return $ctrl.props.deviceCapabilities.includes("alwaysOn");
    }
    
    $ctrl.toggleAlwaysOn = function() {
        const index = $ctrl.props.deviceCapabilities.indexOf("alwaysOn");
        if (index >= 0) {
            $ctrl.props.deviceCapabilities.splice(index, 1);
        } else {
            $ctrl.props.deviceCapabilities.push("alwaysOn");
        }        
    }
    $ctrl.ok = function () {
      $uibModalInstance.close($ctrl.props);
    };

    $ctrl.cancel = function () {
      $uibModalInstance.dismiss('cancel');
    };
  });


angular.module('ui.bootstrap').controller('ShowLog', function ($document, $sce, $uibModalInstance, log) {
    var $ctrl = this;
    
    $ctrl.log = $sce.trustAsHtml(log);

    $ctrl.copy = function() {
        // the clipboard API of the browser is only available with https
        var body = $document[0].getElementById('showLog-body');
        var area = $document[0].createElement('textarea');
        area.value = body.innerText;
        area.className = 'copyArea';
        body.parentNode.appendChild(area);
        area.select();
        var copied = $document[0].execCommand('copy');
        area.remove();
        if (copied) {
            $.jGrowl('Copied');
        } else {
            $.jGrowl('Copying failed, select the text in the window to copy it', {theme : 'jgrowl-error'});
        }
    }

    $ctrl.ok = function () {
      $uibModalInstance.close();
    };
  });

angular.module('ui.bootstrap').controller('ListItems', function ($scope, $http, $uibModal, $uibModalInstance, channel) {
    var $ctrl = this;
    
    $ctrl.items = channel.listItems == undefined ? [] : _.cloneDeep(channel.listItems);
    $ctrl.source = channel.listSource || 'items';
    $ctrl.optionsAction = channel.listOptionsAction || 'close';
    $ctrl.transformation = channel.listTransformation || '';
    
    $ctrl.addItem = function() {
        $ctrl.items.push({});
    }
    
    $ctrl.deleteItem = function(idx) {
        $ctrl.items.splice(idx, 1);
    }
    
    // the file named in the transformation, or one named after the list
    $ctrl.getScriptName = function() {
        var match = /^\s*JS\(\s*([^|?:)]+\.js)\s*[?)]/i.exec($ctrl.transformation || '');
        if (match !== null) {
            return match[1].split('/').pop();
        }
        return ((channel.label || channel.itemName || '').replace(/\W+/g, '_') || 'list') + '.js';
    }

    $ctrl.showScriptTemplate = function() {
        $http.get("templates/list.js")
        .then(function(response) {
            var fileName = $ctrl.getScriptName();
            var id = fileName.replace(/\.js$/i, '').replace(/\W+/g, '_');
            openTemplate($uibModal, {
                title: 'Script for a list',
                variants: [
                    {
                        name: 'Transformation in the UI',
                        hint: 'Create a new transformation of type js in the settings of the openHAB UI and paste this code. '
                                + 'With the ID ' + id + ', the transformation to enter for the list is JS(config:js:' + id + ').',
                        code: response.data
                    },
                    {
                        name: 'Script file',
                        hint: 'Put this file in the folder transform of your openHAB configuration. '
                                + 'The transformation to enter for the list is JS(' + fileName + ').',
                        code: response.data,
                        fileName: fileName
                    }
                ],
                onDownload: function() {
                    if (!$ctrl.transformation) {
                        $ctrl.transformation = 'JS(' + fileName + ')';
                    }
                }
            });
        }, function(response) {
            $.jGrowl(response.status + " " + response.statusText, {theme : 'jgrowl-error'});
        })
    }

    $ctrl.ok = function () {
      $uibModalInstance.close({
          items: $ctrl.items,
          source: $ctrl.source,
          optionsAction: $ctrl.optionsAction,
          transformation: $ctrl.transformation
      });
    };
    
    $ctrl.cancel = function () {
        $uibModalInstance.dismiss('cancel');
      };
  });

// opens a window with code to copy or download, for each of the variants in the template
function openTemplate($uibModal, template) {
    $uibModal.open({
        ariaLabelledBy: 'codeTemplate-title',
        ariaDescribedBy: 'codeTemplate-body',
        templateUrl: 'codeTemplate.html',
        controller: 'CodeTemplate',
        controllerAs: '$ctrl',
        size: 'lg',
        resolve: {
            template: function () {
                return template;
            }
        }
    }).result.then(function () {
    }, function () {
    });
}

angular.module('ui.bootstrap').controller('CodeTemplate', function ($document, $uibModalInstance, template) {
    var $ctrl = this;

    $ctrl.title = template.title;
    $ctrl.variants = template.variants;
    $ctrl.variant = template.variants[0];

    $ctrl.select = function(variant) {
        $ctrl.variant = variant;
    }

    $ctrl.copy = function() {
        // the clipboard API of the browser is only available with https
        var code = $document[0].getElementById('codeTemplate-code');
        code.focus();
        code.select();
        if ($document[0].execCommand('copy')) {
            $.jGrowl('Copied');
        } else {
            $.jGrowl('Copying failed, press Ctrl+C to copy the selected code', {theme : 'jgrowl-error'});
        }
    }

    $ctrl.download = function() {
        saveAs(new Blob([$ctrl.variant.code], {type: "text/javascript"}), $ctrl.variant.fileName);
        if (template.onDownload) {
            template.onDownload();
        }
    }

    $ctrl.close = function () {
        $uibModalInstance.dismiss('cancel');
    };
});
